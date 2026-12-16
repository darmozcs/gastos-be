package com.darmoz.gastos.sync;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

import com.darmoz.gastos.config.GastosProperties;
import com.darmoz.gastos.gmail.GmailService;
import com.darmoz.gastos.gmail.GoogleApi;
import com.darmoz.gastos.template.EmailTemplate;
import com.darmoz.gastos.template.EmailTemplateRepository;
import com.darmoz.gastos.template.TemplateParser;
import com.darmoz.gastos.transaction.CardTransaction;
import com.darmoz.gastos.transaction.CardTransactionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Busca en Gmail los avisos de cada template habilitado, los parsea y guarda los movimientos nuevos.
 * El id del mensaje de Gmail evita duplicados, así que solapar ventanas de búsqueda es seguro.
 */
@Service
public class MailSyncService {

	private static final Logger log = LoggerFactory.getLogger(MailSyncService.class);
	/** Solapamiento con el sync anterior: cubre mails que llegan con demora. */
	static final Duration OVERLAP = Duration.ofDays(1);
	static final int MAX_MESSAGES_PER_TEMPLATE = 2000;

	private final GmailService gmail;
	private final GoogleApi google;
	private final EmailTemplateRepository templates;
	private final CardTransactionRepository transactions;
	private final TemplateParser parser;
	private final GastosProperties properties;
	private final ReentrantLock lock = new ReentrantLock();

	public MailSyncService(GmailService gmail, GoogleApi google, EmailTemplateRepository templates,
			CardTransactionRepository transactions, TemplateParser parser, GastosProperties properties) {
		this.gmail = gmail;
		this.google = google;
		this.templates = templates;
		this.transactions = transactions;
		this.parser = parser;
		this.properties = properties;
	}

	public record SyncResult(boolean connected, int found, int imported, int duplicates, int unparsed) {

		static SyncResult notConnected() {
			return new SyncResult(false, 0, 0, 0, 0);
		}

		SyncResult plus(SyncResult o) {
			return new SyncResult(connected, found + o.found, imported + o.imported, duplicates + o.duplicates,
					unparsed + o.unparsed);
		}
	}

	@Scheduled(fixedDelayString = "${gastos.sync.interval:PT5M}", initialDelayString = "PT30S")
	public void scheduledSync() {
		if (!properties.sync().enabled()) {
			return;
		}
		try {
			var result = sync();
			if (result.imported() > 0 || result.unparsed() > 0) {
				log.info("Sync Gmail: {}", result);
			}
		} catch (GoogleApi.RevokedTokenException e) {
			log.warn(e.getMessage());
		} catch (IllegalStateException e) {
			log.debug("Sync omitido: {}", e.getMessage());
		} catch (RuntimeException e) {
			log.error("Falló el sync de Gmail", e);
		}
	}

	/** Sync incremental desde el último sync (o los últimos initial-days días la primera vez). */
	public SyncResult sync() {
		return locked(() -> {
			var credential = gmail.credential().orElse(null);
			if (credential == null) {
				return SyncResult.notConnected();
			}
			var startedAt = Instant.now();
			var since = credential.getLastSyncAt() != null
					? credential.getLastSyncAt().minus(OVERLAP)
					: startedAt.minus(Duration.ofDays(properties.sync().initialDays()));
			var result = run(gmail.accessToken(credential), since);
			gmail.markSynced(credential.getId(), startedAt);
			return result;
		});
	}

	/** Importa el histórico desde un día dado (no mueve la marca del sync incremental). */
	public SyncResult backfill(LocalDate since) {
		return locked(() -> {
			var credential = gmail.credential().orElse(null);
			if (credential == null) {
				return SyncResult.notConnected();
			}
			return run(gmail.accessToken(credential), since.atStartOfDay(properties.zone()).toInstant());
		});
	}

	private SyncResult run(String accessToken, Instant since) {
		var total = new SyncResult(true, 0, 0, 0, 0);
		for (var template : templates.findByEnabledTrueOrderById()) {
			total = total.plus(runTemplate(accessToken, template, since));
		}
		return total;
	}

	SyncResult runTemplate(String accessToken, EmailTemplate template, Instant since) {
		var query = template.gmailQuery() + " after:" + since.getEpochSecond();
		List<String> ids = google.listMessageIds(accessToken, query, MAX_MESSAGES_PER_TEMPLATE);
		if (ids.isEmpty()) {
			return new SyncResult(true, 0, 0, 0, 0);
		}
		var existing = transactions.findExistingMessageIds(ids);
		int imported = 0;
		int unparsed = 0;
		for (var id : ids) {
			if (existing.contains(id)) {
				continue;
			}
			var message = google.getMessage(accessToken, id);
			try {
				var parsed = parser.parse(template, message.body());
				if (parsed.isEmpty()) {
					unparsed++;
					log.warn("Mail {} de '{}' no matchea el template: {}", id, template.getName(),
							abbreviate(TemplateParser.toPlainText(message.body())));
					continue;
				}
				var p = parsed.get();
				var t = new CardTransaction();
				t.setGmailMessageId(id);
				t.setTemplateId(template.getId());
				t.setCardBrand(p.cardBrand());
				t.setCardLast4(p.cardLast4());
				t.setCurrency(p.currency());
				t.setAmount(p.amount());
				t.setMerchant(p.merchant());
				t.setTransactionAt(p.transactionAt());
				t.setReceivedAt(Instant.ofEpochMilli(message.internalDateMs()));
				transactions.save(t);
				imported++;
			} catch (DataIntegrityViolationException e) {
				// Otro proceso lo guardó en paralelo: cuenta como duplicado.
				log.debug("Mail {} ya estaba guardado", id);
			} catch (RuntimeException e) {
				unparsed++;
				log.warn("Mail {} de '{}' no se pudo convertir: {}", id, template.getName(), e.getMessage());
			}
		}
		int duplicates = ids.size() - imported - unparsed;
		return new SyncResult(true, ids.size(), imported, duplicates, unparsed);
	}

	private SyncResult locked(java.util.function.Supplier<SyncResult> work) {
		if (!lock.tryLock()) {
			throw new IllegalStateException("Ya hay una sincronización en curso");
		}
		try {
			return work.get();
		} finally {
			lock.unlock();
		}
	}

	private static String abbreviate(String s) {
		return s.length() > 300 ? s.substring(0, 300) + "…" : s;
	}
}
