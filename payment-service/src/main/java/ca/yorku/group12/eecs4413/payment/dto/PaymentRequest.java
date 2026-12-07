package ca.yorku.group12.eecs4413.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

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