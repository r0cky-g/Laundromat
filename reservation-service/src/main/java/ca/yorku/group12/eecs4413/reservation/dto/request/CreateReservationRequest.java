package ca.yorku.group12.eecs4413.reservation.dto.request;

import java.time.Instant;
import jakarta.validation.constraints.NotNull;

public class CreateReservationRequest {
	
    @NotNull
    private Integer machineId;

    @NotNull
    private Instant startTime;

    @NotNull
    private Instant endTime;

	public Integer getMachineId() {
		return machineId;
	}

	public void setMachineId(Integer machineId) {
		this.machineId = machineId;
	}

	public Instant getStartTime() {
		return startTime;
	}

	public void setStartTime(Instant startTime) {
		this.startTime = startTime;
	}

	public Instant getEndTime() {
		return endTime;
	}

	public void setEndTime(Instant endTime) {
		this.endTime = endTime;
	}
}
