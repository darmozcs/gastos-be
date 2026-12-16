package com.darmoz.gastos.gmail;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.darmoz.gastos.config.GastosProperties;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** AES-256-GCM para guardar el refresh token de Gmail en la base. Formato: base64(iv || ciphertext). */
@Component
public class TokenCipher {

	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final String base64Key;

	@Autowired
	public TokenCipher(GastosProperties properties) {
		this(properties.tokenKey());
	}

	TokenCipher(String base64Key) {
		this.base64Key = base64Key;
	}

	public String encrypt(String plain) {
		try {
			var iv = new byte[IV_BYTES];
			RANDOM.nextBytes(iv);
			var cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
			var ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("No se pudo encriptar el token", e);
		}
	}

	public String decrypt(String encoded) {
		try {
			var all = Base64.getDecoder().decode(encoded);
			var cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
			return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("No se pudo desencriptar el token (¿cambió GASTOS_TOKEN_KEY?)", e);
		}
	}

	private SecretKeySpec key() {
		if (base64Key == null || base64Key.isBlank()) {
			throw new IllegalStateException("Falta GASTOS_TOKEN_KEY (openssl rand -base64 32)");
		}
		var bytes = Base64.getDecoder().decode(base64Key.trim());
		if (bytes.length != 32) {
			throw new IllegalStateException("GASTOS_TOKEN_KEY debe ser base64 de 32 bytes");
		}
		return new SecretKeySpec(bytes, "AES");
	}
}
