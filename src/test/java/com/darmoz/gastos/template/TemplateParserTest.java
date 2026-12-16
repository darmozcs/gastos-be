package com.darmoz.gastos.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;

public class TemplateParserTest {

	/** Mismo regex que el seed de V1__init.sql. */
	public static final String SANTANDER_REGEX = "(?s)tarjeta\\s+(?<brand>[A-Za-z]+)\\s+terminada en\\s+(?<last4>\\d{4}).*?Importe\\s+(?<currency>[A-Z]{3})\\s+(?<amount>[\\d.]+,\\d{2}).*?Establec\\w*\\s+(?<merchant>.+?)\\s+Fecha y hora\\s+(?<datetime>\\d{2}/\\d{2}/\\d{4} \\d{2}:\\d{2}:\\d{2})";

	public static final String PLAIN_EMAIL = """
			Logo
			Aviso de transacción
			Se realizó una transacción con tu tarjeta
			VISA terminada en 6331
			Importe
			UYU 269,99
			Establecimento
			DLOUBERRIDES
			Fecha y hora
			15/12/2026 15:37:59
			Para ver tus movimientos ingresa a
			www.santander.com.uy o a la app móvil plus.
			¿No hiciste esta transacción?
			Contactanos al 132 o desde el exterior al +598 2915 4411
			""";

	static final String HTML_EMAIL = """
			<html><body><table>
			<tr><td><img alt="Logo"></td></tr>
			<tr><td><h1>Aviso de transacci&oacute;n</h1></td></tr>
			<tr><td>Se realiz&oacute; una transacci&oacute;n con tu tarjeta<br><b>VISA</b>&nbsp;terminada en <b>6331</b></td></tr>
			<tr><td><p>Importe</p><p><strong>USD 1.234,56</strong></p></td></tr>
			<tr><td><p>Establecimento</p><p><strong>TIENDA INGLESA  POCITOS</strong></p></td></tr>
			<tr><td><p>Fecha y hora</p><p>01/03/2026 09:05:00</p></td></tr>
			</table></body></html>
			""";

	private final TemplateParser parser = new TemplateParser();

	public static EmailTemplate santander() {
		var t = new EmailTemplate();
		t.setId(1L);
		t.setName("Santander");
		t.setFromFilter("notificaciones@santander.com.uy");
		t.setBodyRegex(SANTANDER_REGEX);
		t.setDateFormat("dd/MM/yyyy HH:mm:ss");
		t.setDecimalSeparator(",");
		t.setTimezone("America/Montevideo");
		return t;
	}

	@Test
	void parsesThePlainTextEmail() {
		var p = parser.parse(santander(), PLAIN_EMAIL).orElseThrow();

		assertThat(p.cardBrand()).isEqualTo("VISA");
		assertThat(p.cardLast4()).isEqualTo("6331");
		assertThat(p.currency()).isEqualTo("UYU");
		assertThat(p.amount()).isEqualByComparingTo("269.99");
		assertThat(p.merchant()).isEqualTo("DLOUBERRIDES");
		assertThat(p.transactionAt()).isEqualTo(OffsetDateTime.parse("2026-12-15T15:37:59-03:00").toInstant());
	}

	@Test
	void parsesHtmlWithThousandsSeparatorUsdAndMerchantWithSpaces() {
		var p = parser.parse(santander(), HTML_EMAIL).orElseThrow();

		assertThat(p.currency()).isEqualTo("USD");
		assertThat(p.amount()).isEqualByComparingTo(new BigDecimal("1234.56"));
		assertThat(p.merchant()).isEqualTo("TIENDA INGLESA POCITOS");
		assertThat(p.transactionAt()).isEqualTo(OffsetDateTime.parse("2026-03-01T09:05:00-03:00").toInstant());
	}

	@Test
	void returnsEmptyWhenTheEmailIsNotATransaction() {
		assertThat(parser.parse(santander(), "Tu resumen de cuenta está disponible")).isEmpty();
	}

	@Test
	void parsesAmountsWithDotDecimalSeparator() {
		assertThat(TemplateParser.parseAmount("1,234.50", ".")).isEqualByComparingTo("1234.50");
		assertThat(TemplateParser.parseAmount("12.345.678,09", ",")).isEqualByComparingTo("12345678.09");
	}

	@Test
	void validateRejectsRegexWithoutRequiredGroups() {
		assertThatThrownBy(() -> TemplateParser.validate("(?<brand>\\w+)", "dd/MM/yyyy", ",", "UTC"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("last4");
		TemplateParser.validate(SANTANDER_REGEX, "dd/MM/yyyy HH:mm:ss", ",", "America/Montevideo");
	}
}
