package ca.yorku.group12.eecs4413.payment.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class PaymentRequest {

	@NotNull
	private Long reservationId;
	
	@NotBlank
	private String accountId;

	@NotNull
	@DecimalMin(value = "0.00", inclusive = false, message = "amount must be greater than 0")
	@Digits(integer = 8, fraction = 2, message = "amount must have at most 2 decimal places")
	private BigDecimal amount;
	
	@NotBlank
    @Size(min = 3, max = 3)
    private String currency;

	// Optional. Defaults to SUCCESS. Use DECLINED to test the declined path.
	@Pattern(regexp = "SUCCESS|DECLINED", message = "simulatedOutcome must be SUCCESS or DECLINED")
	private String simulatedOutcome;

	public Long getReservationId() { return reservationId; }
	public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
	public String getAccountId() { return accountId; }
	public void setAccountId(String accountId) { this.accountId = accountId; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public String getSimulatedOutcome() { return simulatedOutcome; }
	public void setSimulatedOutcome(String simulatedOutcome) { this.simulatedOutcome = simulatedOutcome; }
}
