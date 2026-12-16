package com.darmoz.gastos.template;

import java.math.BigDecimal;
import java.time.Instant;

/** Datos extraídos de un aviso por mail con un template. */
public record ParsedTransaction(
		String cardBrand,
		String cardLast4,
		String currency,
		BigDecimal amount,
		String merchant,
		Instant transactionAt) {
}
