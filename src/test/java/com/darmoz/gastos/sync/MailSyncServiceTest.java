package com.darmoz.gastos.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.darmoz.gastos.config.GastosProperties;
import com.darmoz.gastos.gmail.GmailService;
import com.darmoz.gastos.gmail.GoogleApi;
import com.darmoz.gastos.template.EmailTemplateRepository;
import com.darmoz.gastos.template.TemplateParser;
import com.darmoz.gastos.template.TemplateParserTest;
import com.darmoz.gastos.transaction.CardTransaction;
import com.darmoz.gastos.transaction.CardTransactionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MailSyncServiceTest {

	private final GoogleApi google = mock(GoogleApi.class);
	private final CardTransactionRepository transactions = mock(CardTransactionRepository.class);
	private final Set<String> saved = new HashSet<>();
	private MailSyncService service;

	@BeforeEach
	void setUp() {
		var props = new GastosProperties("America/Montevideo", "http://ui/", "",
				new GastosProperties.Google("id", "secret", "http://cb"),
				new GastosProperties.Sync(true, Duration.ofMinutes(5), 30));
		service = new MailSyncService(mock(GmailService.class), google, mock(EmailTemplateRepository.class),
				transactions, new TemplateParser(), props);

		// La "base": lo guardado queda registrado y aparece como existente en la próxima corrida.
		when(transactions.findExistingMessageIds(any())).thenAnswer(inv -> {
			var ids = inv.<List<String>>getArgument(0);
			var found = new HashSet<String>();
			ids.stream().filter(saved::contains).forEach(found::add);
			return found;
		});
		when(transactions.save(any(CardTransaction.class))).thenAnswer(inv -> {
			CardTransaction t = inv.getArgument(0);
			saved.add(t.getGmailMessageId());
			return t;
		});
		when(google.listMessageIds(anyString(), anyString(), anyInt())).thenReturn(List.of("m1", "m2"));
		when(google.getMessage("tok", "m1"))
				.thenReturn(new GoogleApi.MailMessage("m1", 1765824000000L, TemplateParserTest.PLAIN_EMAIL));
		when(google.getMessage("tok", "m2"))
				.thenReturn(new GoogleApi.MailMessage("m2", 1765824000000L, "Tu resumen está disponible"));
	}

	@Test
	void importsParsedMessagesAndCountsUnparsed() {
		var result = service.runTemplate("tok", TemplateParserTest.santander(), Instant.parse("2026-12-01T00:00:00Z"));

		assertThat(result).isEqualTo(new MailSyncService.SyncResult(true, 2, 1, 0, 1));
		var captor = ArgumentCaptor.forClass(CardTransaction.class);
		verify(transactions).save(captor.capture());
		assertThat(captor.getValue().getGmailMessageId()).isEqualTo("m1");
		assertThat(captor.getValue().getMerchant()).isEqualTo("DLOUBERRIDES");
		assertThat(captor.getValue().getAmount()).isEqualByComparingTo("269.99");
	}

	@Test
	void sameMessageTwiceIsStoredOnce() {
		var template = TemplateParserTest.santander();
		service.runTemplate("tok", template, Instant.parse("2026-12-01T00:00:00Z"));
		var second = service.runTemplate("tok", template, Instant.parse("2026-12-01T00:00:00Z"));

		verify(transactions, times(1)).save(any());
		verify(google, times(1)).getMessage("tok", "m1");
		assertThat(second.imported()).isZero();
		assertThat(second.duplicates()).isEqualTo(1);
	}

	@Test
	void searchesGmailWithTheTemplateQueryAndDate() {
		var since = Instant.parse("2026-12-01T00:00:00Z");
		when(google.listMessageIds(anyString(), anyString(), anyInt())).thenReturn(List.of());

		service.runTemplate("tok", TemplateParserTest.santander(), since);

		verify(google).listMessageIds(eq("tok"),
				eq("from:notificaciones@santander.com.uy after:" + since.getEpochSecond()), anyInt());
		verify(transactions, never()).save(any());
	}
}
