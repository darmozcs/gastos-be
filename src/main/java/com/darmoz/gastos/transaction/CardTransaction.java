package com.darmoz.gastos.transaction;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "gas_card_transaction")
public class CardTransaction {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "gmail_message_id", nullable = false, unique = true)
	private String gmailMessageId;

	@Column(name = "template_id", nullable = false)
	private Long templateId;

	@Column(name = "card_brand", nullable = false)
	private String cardBrand;

	@Column(name = "card_last4", nullable = false, length = 4)
	private String cardLast4;

	@Column(nullable = false, length = 3)
	private String currency;

	@Column(nullable = false, precision = 14, scale = 2)
	private BigDecimal amount;

	@Column(nullable = false)
	private String merchant;

	@Column(name = "transaction_at", nullable = false)
	private Instant transactionAt;

	@Column(name = "received_at", nullable = false)
	private Instant receivedAt;

	@Column(name = "created_at", nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	public Long getId() { return id; }
	public String getGmailMessageId() { return gmailMessageId; }
	public void setGmailMessageId(String gmailMessageId) { this.gmailMessageId = gmailMessageId; }
	public Long getTemplateId() { return templateId; }
	public void setTemplateId(Long templateId) { this.templateId = templateId; }
	public String getCardBrand() { return cardBrand; }
	public void setCardBrand(String cardBrand) { this.cardBrand = cardBrand; }
	public String getCardLast4() { return cardLast4; }
	public void setCardLast4(String cardLast4) { this.cardLast4 = cardLast4; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getMerchant() { return merchant; }
	public void setMerchant(String merchant) { this.merchant = merchant; }
	public Instant getTransactionAt() { return transactionAt; }
	public void setTransactionAt(Instant transactionAt) { this.transactionAt = transactionAt; }
	public Instant getReceivedAt() { return receivedAt; }
	public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }
	public Instant getCreatedAt() { return createdAt; }
}
