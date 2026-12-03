package ca.yorku.group12.eecs4413.reservation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import ca.yorku.group12.eecs4413.reservation.entity.MachineType;

@JsonIgnoreProperties(ignoreUnknown = true)
public class MachineViewDTO {
	
    private int id;
    private MachineType type;
    private String status;
	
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
	
    public String getStatus() {
		return status;
	}
	
    public void setStatus(String status) {
		this.status = status;
	}       
}
