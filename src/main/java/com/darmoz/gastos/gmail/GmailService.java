package com.darmoz.gastos.gmail;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cuenta de Gmail conectada y su access token (se renueva con el refresh token guardado). */
@Service
public class GmailService {

	private final GmailCredentialRepository repository;
	private final GoogleApi google;
	private final TokenCipher cipher;

	private String cachedAccessToken;
	private Instant cachedUntil = Instant.EPOCH;

	public GmailService(GmailCredentialRepository repository, GoogleApi google, TokenCipher cipher) {
		this.repository = repository;
		this.google = google;
		this.cipher = cipher;
	}

	public record Status(boolean connected, String email, Instant lastSyncAt) {
	}

	public Status status() {
		return repository.findFirstByOrderByConnectedAtDesc()
				.map(c -> new Status(true, c.getEmail(), c.getLastSyncAt()))
				.orElse(new Status(false, null, null));
	}

	public Optional<GmailCredential> credential() {
		return repository.findFirstByOrderByConnectedAtDesc();
	}

	/** Cierra el flujo OAuth: canjea el code y guarda (reemplaza) la credencial. */
	@Transactional
	public synchronized Status connect(String code) {
		var tokens = google.exchangeCode(code);
		if (tokens.refreshToken() == null) {
			throw new IllegalStateException("Google no devolvió refresh token; quitá el acceso de la app en tu cuenta y reintentá");
		}
		var email = google.profileEmail(tokens.accessToken());
		var previous = repository.findFirstByOrderByConnectedAtDesc();
		repository.deleteAll();
		var credential = new GmailCredential();
		credential.setEmail(email);
		credential.setRefreshTokenEnc(cipher.encrypt(tokens.refreshToken()));
		credential.setConnectedAt(Instant.now());
		// Misma cuenta: se conserva hasta dónde se sincronizó.
		previous.filter(p -> p.getEmail().equalsIgnoreCase(email)).ifPresent(p -> credential.setLastSyncAt(p.getLastSyncAt()));
		repository.save(credential);
		cachedAccessToken = tokens.accessToken();
		cachedUntil = Instant.now().plusSeconds(Math.max(0, tokens.expiresIn() - 60));
		return status();
	}

	@Transactional
	public synchronized void disconnect() {
		repository.deleteAll();
		cachedAccessToken = null;
		cachedUntil = Instant.EPOCH;
	}

	public synchronized String accessToken(GmailCredential credential) {
		if (cachedAccessToken != null && Instant.now().isBefore(cachedUntil)) {
			return cachedAccessToken;
		}
		var tokens = google.refresh(cipher.decrypt(credential.getRefreshTokenEnc()));
		cachedAccessToken = tokens.accessToken();
		cachedUntil = Instant.now().plusSeconds(Math.max(0, tokens.expiresIn() - 60));
		return cachedAccessToken;
	}

	@Transactional
	public void markSynced(Long credentialId, Instant at) {
		repository.findById(credentialId).ifPresent(c -> c.setLastSyncAt(at));
	}
}
