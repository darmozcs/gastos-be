package com.darmoz.gastos.gmail;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "gas_gmail_credential")
public class GmailCredential {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private String email;

	@Column(name = "refresh_token_enc", nullable = false, columnDefinition = "text")
	private String refreshTokenEnc;

	@Column(name = "last_sync_at")
	private Instant lastSyncAt;

	@Column(name = "connected_at", nullable = false)
	private Instant connectedAt;

	public Long getId() { return id; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getRefreshTokenEnc() { return refreshTokenEnc; }
	public void setRefreshTokenEnc(String refreshTokenEnc) { this.refreshTokenEnc = refreshTokenEnc; }
	public Instant getLastSyncAt() { return lastSyncAt; }
	public void setLastSyncAt(Instant lastSyncAt) { this.lastSyncAt = lastSyncAt; }
	public Instant getConnectedAt() { return connectedAt; }
	public void setConnectedAt(Instant connectedAt) { this.connectedAt = connectedAt; }
}
