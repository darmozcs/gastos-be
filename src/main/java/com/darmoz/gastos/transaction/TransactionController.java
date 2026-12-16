package com.darmoz.gastos.transaction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;

import com.darmoz.gastos.config.GastosProperties;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions")
@Transactional(readOnly = true)
public class TransactionController {

	private final CardTransactionRepository repository;
	private final EntityManager em;
	private final ZoneId zone;

	public TransactionController(CardTransactionRepository repository, EntityManager em, GastosProperties properties) {
		this.repository = repository;
		this.em = em;
		this.zone = properties.zone();
	}

	public record TransactionDto(Long id, String cardBrand, String cardLast4, String currency, BigDecimal amount,
			String merchant, Instant transactionAt, Instant receivedAt) {

		static TransactionDto of(CardTransaction t) {
			return new TransactionDto(t.getId(), t.getCardBrand(), t.getCardLast4(), t.getCurrency(), t.getAmount(),
					t.getMerchant(), t.getTransactionAt(), t.getReceivedAt());
		}
	}

	public record PageDto<T>(List<T> content, long totalElements, int page, int size) {
	}

	public record CurrencyTotal(String currency, BigDecimal total, long count) {
	}

	public record CardDto(String cardBrand, String cardLast4) {
	}

	@GetMapping
	public PageDto<TransactionDto> list(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String card,
			@RequestParam(required = false) String merchant,
			@RequestParam(required = false) String currency,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "25") int size) {
		var filter = new TransactionFilter(from, to, card, merchant, currency);
		var pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, 200),
				Sort.by(Sort.Order.desc("transactionAt"), Sort.Order.desc("id")));
		var result = repository.findAll(filter.toSpecification(zone), pageable);
		return new PageDto<>(result.map(TransactionDto::of).getContent(), result.getTotalElements(),
				result.getNumber(), result.getSize());
	}

	/** Total y cantidad por moneda con los mismos filtros del listado. */
	@GetMapping("/summary")
	public List<CurrencyTotal> summary(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(required = false) String card,
			@RequestParam(required = false) String merchant,
			@RequestParam(required = false) String currency) {
		var filter = new TransactionFilter(from, to, card, merchant, currency);
		var cb = em.getCriteriaBuilder();
		var query = cb.createTupleQuery();
		var root = query.from(CardTransaction.class);
		var currencyPath = root.<String>get("currency");
		query.multiselect(currencyPath, cb.sum(root.<BigDecimal>get("amount")), cb.count(root))
				.where(filter.predicates(root, cb, zone))
				.groupBy(currencyPath)
				.orderBy(cb.asc(currencyPath));
		return em.createQuery(query).getResultList().stream()
				.map((Tuple t) -> new CurrencyTotal(t.get(0, String.class), t.get(1, BigDecimal.class), t.get(2, Long.class)))
				.toList();
	}

	@GetMapping("/cards")
	public List<CardDto> cards() {
		return repository.findCards().stream().map(c -> new CardDto(c.getCardBrand(), c.getCardLast4())).toList();
	}
}
