package com.darmoz.gastos.template;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

/**
 * Aplica un {@link EmailTemplate} al cuerpo de un mail.
 * El HTML se pasa a texto plano con los espacios colapsados, así el regex no depende del maquetado.
 */
@Component
public class TemplateParser {

	static final List<String> REQUIRED_GROUPS = List.of("brand", "last4", "currency", "amount", "merchant", "datetime");

	/** HTML o texto → texto plano de una sola línea con espacios simples. */
	public static String toPlainText(String body) {
		if (body == null) {
			return "";
		}
		var text = body.contains("<") ? Jsoup.parse(body).text() : body;
		return text.replace(' ', ' ').replaceAll("\\s+", " ").trim();
	}

	public Optional<ParsedTransaction> parse(EmailTemplate template, String body) {
		Matcher m = Pattern.compile(template.getBodyRegex()).matcher(toPlainText(body));
		if (!m.find()) {
			return Optional.empty();
		}
		var formatter = DateTimeFormatter.ofPattern(template.getDateFormat());
		var transactionAt = LocalDateTime.parse(m.group("datetime").trim(), formatter)
				.atZone(ZoneId.of(template.getTimezone()))
				.toInstant();
		return Optional.of(new ParsedTransaction(
				m.group("brand").trim().toUpperCase(),
				m.group("last4").trim(),
				m.group("currency").trim().toUpperCase(),
				parseAmount(m.group("amount"), template.getDecimalSeparator()),
				m.group("merchant").trim(),
				transactionAt));
	}

	/** "1.234,56" con separador ',' → 1234.56; "1,234.56" con separador '.' → 1234.56. */
	static BigDecimal parseAmount(String raw, String decimalSeparator) {
		var s = raw.trim().replace(" ", "");
		if (",".equals(decimalSeparator)) {
			s = s.replace(".", "").replace(',', '.');
		} else {
			s = s.replace(",", "");
		}
		return new BigDecimal(s);
	}

	/** Valida un template antes de guardarlo. Lanza IllegalArgumentException con el motivo. */
	public static void validate(String bodyRegex, String dateFormat, String decimalSeparator, String timezone) {
		try {
			var pattern = Pattern.compile(bodyRegex);
			for (var group : REQUIRED_GROUPS) {
				if (!pattern.pattern().contains("(?<" + group + ">")) {
					throw new IllegalArgumentException("Al regex le falta el grupo con nombre '" + group + "'");
				}
			}
		} catch (PatternSyntaxException e) {
			throw new IllegalArgumentException("Regex inválido: " + e.getDescription());
		}
		try {
			DateTimeFormatter.ofPattern(dateFormat);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("Formato de fecha inválido: " + dateFormat);
		}
		if (!",".equals(decimalSeparator) && !".".equals(decimalSeparator)) {
			throw new IllegalArgumentException("El separador decimal debe ser ',' o '.'");
		}
		try {
			ZoneId.of(timezone);
		} catch (Exception e) {
			throw new IllegalArgumentException("Zona horaria inválida: " + timezone);
		}
	}

	/** Igual que parse, pero un fallo de formato (fecha/monto) se informa como IllegalArgumentException. */
	public Optional<ParsedTransaction> tryParse(EmailTemplate template, String body) {
		try {
			return parse(template, body);
		} catch (DateTimeParseException | NumberFormatException e) {
			throw new IllegalArgumentException("El regex matcheó pero no se pudo convertir: " + e.getMessage());
		}
	}
}
