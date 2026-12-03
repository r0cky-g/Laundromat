package ca.yorku.group12.eecs4413.payment.dto;

import java.math.BigDecimal;

import ca.yorku.group12.eecs4413.payment.entity.PaymentStatus;

public class PaymentResponse {
	
    private Long paymentId;
    private Long reservationId;
    private String accountId;
    private BigDecimal amount;
    private String currency;
    private PaymentStatus status;
	
    public Long getPaymentId() { return paymentId; }
    public void setPaymentId(Long paymentId) { this.paymentId = paymentId; }
    public Long getReservationId() { return reservationId; }
    public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
    public String getAccountId() { return accountId; }
    public void setAccountId(String accountId) { this.accountId = accountId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus status) { this.status = status; }
}
