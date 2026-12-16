package com.darmoz.gastos.merchant;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Nombre propio que el usuario le da a un comercio (merchant = texto original del correo). */
@Entity
@Table(name = "gas_merchant_alias")
public class MerchantAlias {

	@Id
	private String merchant;

	@Column(nullable = false, length = 100)
	private String alias;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected MerchantAlias() {
	}

	public MerchantAlias(String merchant, String alias) {
		this.merchant = merchant;
		setAlias(alias);
	}

	public String getMerchant() { return merchant; }
	public String getAlias() { return alias; }

	public void setAlias(String alias) {
		this.alias = alias;
		this.updatedAt = Instant.now();
	}

	public Instant getUpdatedAt() { return updatedAt; }
}
