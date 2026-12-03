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

	@NotNull
	@DecimalMin(value = "0.00", inclusive = false, message = "amount must be greater than 0")
	@Digits(integer = 8, fraction = 2, message = "amount must have at most 2 decimal places")
	private BigDecimal amount;

	// Optional. Defaults to SUCCESS. Use DECLINED to test the declined path.
	@Pattern(regexp = "SUCCESS|DECLINED", message = "simulatedOutcome must be SUCCESS or DECLINED")
	private String simulatedOutcome;

	public Long getReservationId() { return reservationId; }
	public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getSimulatedOutcome() { return simulatedOutcome; }
	public void setSimulatedOutcome(String simulatedOutcome) { this.simulatedOutcome = simulatedOutcome; }
}