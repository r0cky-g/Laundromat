package ca.yorku.group12.eecs4413.payment.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** One payment attempt. Every attempt is kept, so a reservation can have several rows. */
@Entity
@Table(name = "payments")
public class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "payment_id")
	private Long paymentId;

	@Column(name = "account_id", nullable = false)
	private String accountId;

	@Column(name = "reservation_id", nullable = false)
	private Long reservationId;

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal amount;
	
	@Column(name = "currency", nullable = false, length = 3)
	private String currency = "CAD";

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PaymentStatus status;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@Column(name = "refunded_at")
	private LocalDateTime refundedAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = LocalDateTime.now();
		}
	}

	public Long getPaymentId() { return paymentId; }
	public String getAccountId() { return accountId; }
	public void setAccountId(String accountId) { this.accountId = accountId; }
	public Long getReservationId() { return reservationId; }
	public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public PaymentStatus getStatus() { return status; }
	public void setStatus(PaymentStatus status) { this.status = status; }
	public LocalDateTime getCreatedAt() { return createdAt; }
	public LocalDateTime getRefundedAt() { return refundedAt; }
	public void setRefundedAt(LocalDateTime refundedAt) { this.refundedAt = refundedAt; }
}
