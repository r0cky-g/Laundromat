package ca.yorku.group12.eecs4413.reservation.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import ca.yorku.group12.eecs4413.reservation.entity.MachineType;

@JsonIgnoreProperties(ignoreUnknown = true)
public class MachineViewDTO {
	
    private int id;
    private MachineType type;
    private MachineStatus status;
    private Instant cycleEndsAt;
	
    public int getId() {
		return id;
	}
	
    public void setId(int id) {
		this.id = id;
	}
	
    public MachineType getType() {
		return type;
	}
	
    public void setType(MachineType type) {
		this.type = type;
	}

	public MachineStatus getStatus() {
		return status;
	}

	public void setStatus(MachineStatus status) {
		this.status = status;
	}

	public Instant getCycleEndsAt() {
		return cycleEndsAt;
	}

	public void setCycleEndsAt(Instant cycleEndsAt) {
		this.cycleEndsAt = cycleEndsAt;
	}
}
