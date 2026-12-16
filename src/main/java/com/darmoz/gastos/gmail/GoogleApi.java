package com.darmoz.gastos.gmail;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.darmoz.gastos.config.GastosProperties;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Llamadas REST a Google: OAuth 2.0 y Gmail API v1 (solo lectura). */
@Component
public class GoogleApi {

	static final String SCOPE = "https://www.googleapis.com/auth/gmail.readonly";
	private static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
	private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
	private static final String GMAIL_URL = "https://gmail.googleapis.com/gmail/v1/users/me";

	private final GastosProperties.Google google;
	private final RestClient http = RestClient.create();

	public GoogleApi(GastosProperties properties) {
		this.google = properties.google();
	}

	// ---------- OAuth ----------

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record TokenResponse(
			@JsonProperty("access_token") String accessToken,
			@JsonProperty("expires_in") long expiresIn,
			@JsonProperty("refresh_token") String refreshToken) {
	}

	/** Se lanza cuando Google rechaza el refresh token (revocado o vencido): hay que reconectar. */
	public static class RevokedTokenException extends IllegalStateException {
		public RevokedTokenException() {
			super("Google rechazó el acceso a Gmail: volvé a conectar la cuenta");
		}
	}

	public String authorizationUrl(String state) {
		requireConfigured();
		Map<String, String> params = Map.of(
				"client_id", google.clientId(),
				"redirect_uri", google.redirectUri(),
				"response_type", "code",
				"scope", SCOPE,
				"access_type", "offline",
				"prompt", "consent",
				"state", state);
		return AUTH_URL + "?" + params.entrySet().stream()
				.map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
				.collect(Collectors.joining("&"));
	}

	public TokenResponse exchangeCode(String code) {
		requireConfigured();
		var form = new LinkedMultiValueMap<String, String>();
		form.add("code", code);
		form.add("client_id", google.clientId());
		form.add("client_secret", google.clientSecret());
		form.add("redirect_uri", google.redirectUri());
		form.add("grant_type", "authorization_code");
		return postToken(form);
	}

	public TokenResponse refresh(String refreshToken) {
		requireConfigured();
		var form = new LinkedMultiValueMap<String, String>();
		form.add("refresh_token", refreshToken);
		form.add("client_id", google.clientId());
		form.add("client_secret", google.clientSecret());
		form.add("grant_type", "refresh_token");
		try {
			return postToken(form);
		} catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Unauthorized e) {
			throw new RevokedTokenException();
		}
	}

	private TokenResponse postToken(LinkedMultiValueMap<String, String> form) {
		return http.post().uri(TOKEN_URL)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve()
				.body(TokenResponse.class);
	}

	private void requireConfigured() {
		if (!google.configured()) {
			throw new IllegalStateException("Faltan GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET");
		}
	}

	// ---------- Gmail ----------

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Profile(String emailAddress) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record MessageRef(String id) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record MessageList(List<MessageRef> messages, String nextPageToken) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Body(String data) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Part(String mimeType, Body body, List<Part> parts) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Message(String id, String internalDate, Part payload) {
	}

	/** Un mail ya descargado: id, fecha de recepción (epoch ms) y cuerpo (HTML si hay, si no texto). */
	public record MailMessage(String id, long internalDateMs, String body) {
	}

	public String profileEmail(String accessToken) {
		return http.get().uri(GMAIL_URL + "/profile")
				.headers(h -> h.setBearerAuth(accessToken))
				.retrieve().body(Profile.class).emailAddress();
	}

	/** Ids de todos los mensajes que matchean la consulta (paginando, tope de seguridad maxResults). */
	public List<String> listMessageIds(String accessToken, String query, int maxResults) {
		var ids = new ArrayList<String>();
		String pageToken = null;
		do {
			final String token = pageToken;
			var page = http.get()
					.uri(GMAIL_URL + "/messages?q={q}&maxResults=100" + (token != null ? "&pageToken={p}" : ""),
							token != null ? new Object[] { query, token } : new Object[] { query })
					.headers(h -> h.setBearerAuth(accessToken))
					.retrieve().body(MessageList.class);
			if (page == null) {
				break;
			}
			if (page.messages() != null) {
				page.messages().forEach(m -> ids.add(m.id()));
			}
			pageToken = page.nextPageToken();
		} while (pageToken != null && ids.size() < maxResults);
		return ids;
	}

	public MailMessage getMessage(String accessToken, String id) {
		var msg = http.get().uri(GMAIL_URL + "/messages/{id}?format=full", id)
				.headers(h -> h.setBearerAuth(accessToken))
				.retrieve().body(Message.class);
		long internalDate = msg.internalDate() != null ? Long.parseLong(msg.internalDate()) : System.currentTimeMillis();
		return new MailMessage(msg.id(), internalDate, extractBody(msg.payload()));
	}

	/** Recorre las partes MIME y devuelve el text/html (o, si no hay, el text/plain) decodificado. */
	static String extractBody(Part payload) {
		var html = findPart(payload, "text/html");
		if (html != null) {
			return html;
		}
		var plain = findPart(payload, "text/plain");
		return plain != null ? plain : "";
	}

	private static String findPart(Part part, String mimeType) {
		if (part == null) {
			return null;
		}
		if (mimeType.equalsIgnoreCase(part.mimeType()) && part.body() != null && part.body().data() != null) {
			return new String(Base64.getUrlDecoder().decode(part.body().data()), StandardCharsets.UTF_8);
		}
		if (part.parts() != null) {
			for (var child : part.parts()) {
				var found = findPart(child, mimeType);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
