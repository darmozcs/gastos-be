package com.darmoz.gastos.gmail;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.darmoz.gastos.config.GastosProperties;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gmail")
public class GmailController {

	private static final Logger log = LoggerFactory.getLogger(GmailController.class);
	private static final SecureRandom RANDOM = new SecureRandom();

	private final GmailService gmail;
	private final GoogleApi google;
	private final String uiUrl;
	/** state OAuth → vencimiento (anti-CSRF). Una sola instancia, alcanza con memoria. */
	private final Map<String, Instant> pendingStates = new ConcurrentHashMap<>();

	public GmailController(GmailService gmail, GoogleApi google, GastosProperties properties) {
		this.gmail = gmail;
		this.google = google;
		this.uiUrl = properties.uiUrl();
	}

	@GetMapping("/status")
	public GmailService.Status status() {
		return gmail.status();
	}

	/** Redirige a la pantalla de consentimiento de Google (permiso de solo lectura). */
	@GetMapping("/connect")
	public ResponseEntity<Void> connect() {
		var now = Instant.now();
		pendingStates.values().removeIf(exp -> exp.isBefore(now));
		var bytes = new byte[16];
		RANDOM.nextBytes(bytes);
		var state = HexFormat.of().formatHex(bytes);
		pendingStates.put(state, now.plusSeconds(600));
		return redirect(google.authorizationUrl(state));
	}

	@GetMapping("/callback")
	public ResponseEntity<Void> callback(@RequestParam(required = false) String code,
			@RequestParam(required = false) String state,
			@RequestParam(required = false) String error) {
		var expires = state != null ? pendingStates.remove(state) : null;
		if (expires == null || expires.isBefore(Instant.now())) {
			return backToUi("error", "Solicitud vencida, reintentá la conexión");
		}
		if (error != null || code == null) {
			return backToUi("error", error != null ? error : "Sin código de autorización");
		}
		try {
			gmail.connect(code);
			return backToUi("connected", null);
		} catch (RuntimeException e) {
			log.warn("No se pudo conectar Gmail", e);
			return backToUi("error", e.getMessage());
		}
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void disconnect() {
		gmail.disconnect();
	}

	private ResponseEntity<Void> backToUi(String result, String message) {
		var url = uiUrl + (uiUrl.contains("?") ? "&" : "?") + "gmail=" + result;
		if (message != null) {
			url += "&message=" + URLEncoder.encode(message, StandardCharsets.UTF_8);
		}
		return redirect(url);
	}

	private static ResponseEntity<Void> redirect(String url) {
		return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(url)).build();
	}
}
