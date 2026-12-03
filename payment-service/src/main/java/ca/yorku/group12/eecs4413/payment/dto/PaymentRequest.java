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

	// Optional. Defaults to SUCCESS. Use DECLINED to test the declined path.
	@Pattern(regexp = "SUCCESS|DECLINED", message = "simulatedOutcome must be SUCCESS or DECLINED")
	private String simulatedOutcome;

	public Long getReservationId() { return reservationId; }
	public void setReservationId(Long reservationId) { this.reservationId = reservationId; }
	public String getSimulatedOutcome() { return simulatedOutcome; }
	public void setSimulatedOutcome(String simulatedOutcome) { this.simulatedOutcome = simulatedOutcome; }
}