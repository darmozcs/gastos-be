package com.darmoz.gastos.merchant;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Comercios que aparecen en los movimientos y sus nombres propios. */
@RestController
@RequestMapping("/api/merchants")
public class MerchantController {

	static final int MAX_ALIAS = 100;

	private final MerchantAliasRepository aliases;
	private final EntityManager em;

	public MerchantController(MerchantAliasRepository aliases, EntityManager em) {
		this.aliases = aliases;
		this.em = em;
	}

	public record MerchantDto(String merchant, String alias, long count, Instant lastAt) {
	}

	public record AliasRequest(String merchant, String alias) {
	}

	@GetMapping
	@Transactional(readOnly = true)
	public List<MerchantDto> list() {
		List<Tuple> rows = em.createQuery("""
				select t.merchant, count(t), max(t.transactionAt) from CardTransaction t
				group by t.merchant order by max(t.transactionAt) desc""", Tuple.class).getResultList();
		Map<String, String> byMerchant = aliases.findAll().stream()
				.collect(Collectors.toMap(MerchantAlias::getMerchant, MerchantAlias::getAlias));
		return rows.stream()
				.map(r -> new MerchantDto(r.get(0, String.class), byMerchant.get(r.get(0, String.class)),
						r.get(1, Long.class), r.get(2, Instant.class)))
				.toList();
	}

	/** Pone o cambia el nombre propio de un comercio; alias vacío lo quita. */
	@PutMapping("/alias")
	@Transactional
	public MerchantDto setAlias(@RequestBody AliasRequest request) {
		String merchant = request.merchant() == null ? "" : request.merchant();
		if (merchant.isBlank()) {
			throw new IllegalArgumentException("Falta el comercio");
		}
		String alias = request.alias() == null ? "" : request.alias().strip();
		if (alias.length() > MAX_ALIAS) {
			throw new IllegalArgumentException("El nombre puede tener hasta " + MAX_ALIAS + " caracteres");
		}
		if (alias.isEmpty()) {
			aliases.deleteById(merchant);
		} else {
			aliases.findById(merchant).ifPresentOrElse(a -> a.setAlias(alias),
					() -> aliases.save(new MerchantAlias(merchant, alias)));
		}
		Tuple stats = em.createQuery("""
				select count(t), max(t.transactionAt) from CardTransaction t where t.merchant = :m""", Tuple.class)
				.setParameter("m", merchant).getSingleResult();
		return new MerchantDto(merchant, alias.isEmpty() ? null : alias, stats.get(0, Long.class),
				stats.get(1, Instant.class));
	}
}
