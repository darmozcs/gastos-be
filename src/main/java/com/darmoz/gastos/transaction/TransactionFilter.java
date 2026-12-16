package com.darmoz.gastos.transaction;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.springframework.data.jpa.domain.Specification;

/** Filtros del listado. from/to son días (inclusive) en la zona horaria configurada. */
public record TransactionFilter(LocalDate from, LocalDate to, String card, String merchant, String currency) {

	public Predicate[] predicates(Root<CardTransaction> root, CriteriaBuilder cb, ZoneId zone) {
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
			list.add(cb.like(cb.lower(root.get("merchant")), "%" + merchant.trim().toLowerCase() + "%"));
		}
		if (currency != null && !currency.isBlank()) {
			list.add(cb.equal(root.get("currency"), currency.trim().toUpperCase()));
		}
		return list.toArray(Predicate[]::new);
	}

	public Specification<CardTransaction> toSpecification(ZoneId zone) {
		return (root, query, cb) -> cb.and(predicates(root, cb, zone));
	}
}
