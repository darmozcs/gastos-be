package com.darmoz.gastos.gmail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.Test;

class GmailInternalsTest {

	private static String b64url(String s) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	void extractBodyPrefersHtmlInNestedMultipart() {
		var payload = new GoogleApi.Part("multipart/mixed", null, List.of(
				new GoogleApi.Part("multipart/alternative", null, List.of(
						new GoogleApi.Part("text/plain", new GoogleApi.Body(b64url("texto plano")), null),
						new GoogleApi.Part("text/html", new GoogleApi.Body(b64url("<p>transacción</p>")), null)))));

		assertThat(GoogleApi.extractBody(payload)).isEqualTo("<p>transacción</p>");
	}

	@Test
	void extractBodyFallsBackToPlainText() {
		var payload = new GoogleApi.Part("text/plain", new GoogleApi.Body(b64url("solo texto")), null);

		assertThat(GoogleApi.extractBody(payload)).isEqualTo("solo texto");
	}

	@Test
	void cipherRoundTripsAndUsesRandomIv() {
		var key = Base64.getEncoder().encodeToString(new byte[32]);
		var cipher = new TokenCipher(key);

		var a = cipher.encrypt("1//refresh-token");
		var b = cipher.encrypt("1//refresh-token");

		assertThat(a).isNotEqualTo(b);
		assertThat(cipher.decrypt(a)).isEqualTo("1//refresh-token");
	}

	@Test
	void cipherRequiresA32ByteKey() {
		assertThatThrownBy(() -> new TokenCipher("").encrypt("x")).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> new TokenCipher(Base64.getEncoder().encodeToString(new byte[16])).encrypt("x"))
				.isInstanceOf(IllegalStateException.class);
	}
}
