package com.darmoz.gastos.transaction;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.CommonAbstractCriteria;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import com.darmoz.gastos.merchant.MerchantAlias;

import org.springframework.data.jpa.domain.Specification;

/**
 * Filtros del listado. from/to son días (inclusive) en la zona horaria configurada. merchant busca por texto;
 * merchants filtra por esos comercios exactos (nombre original del correo).
 */
public record TransactionFilter(LocalDate from, LocalDate to, String card, String merchant, List<String> merchants,
		String currency) {

	public Predicate[] predicates(Root<CardTransaction> root, CommonAbstractCriteria query, CriteriaBuilder cb,
			ZoneId zone) {
		List<Predicate> list = new ArrayList<>();
		if (from != null) {
			Instant start = from.atStartOfDay(zone).toInstant();
			list.add(cb.greaterThanOrEqualTo(root.get("transactionAt"), start));
		}
		if (to != null) {
			Instant end = to.plusDays(1).atStartOfDay(zone).toInstant();
			list.add(cb.lessThan(root.get("transactionAt"), end));
		}
		if (card != null && !card.isBlank()) {
			list.add(cb.equal(root.get("cardLast4"), card.trim()));
		}
		if (merchant != null && !merchant.isBlank()) {
			// Busca en el nombre original y en el nombre propio (alias) del comercio.
			String pattern = "%" + merchant.trim().toLowerCase() + "%";
			Subquery<String> aliased = query.subquery(String.class);
			Root<MerchantAlias> alias = aliased.from(MerchantAlias.class);
			aliased.select(alias.get("merchant")).where(cb.like(cb.lower(alias.get("alias")), pattern));
			list.add(cb.or(cb.like(cb.lower(root.get("merchant")), pattern), root.get("merchant").in(aliased)));
		}
		if (merchants != null && !merchants.isEmpty()) {
			list.add(root.get("merchant").in(merchants));
		}
		if (currency != null && !currency.isBlank()) {
			list.add(cb.equal(root.get("currency"), currency.trim().toUpperCase()));
		}
		return list.toArray(Predicate[]::new);
	}

	public Specification<CardTransaction> toSpecification(ZoneId zone) {
		return (root, query, cb) -> cb.and(predicates(root, query, cb, zone));
	}
}
