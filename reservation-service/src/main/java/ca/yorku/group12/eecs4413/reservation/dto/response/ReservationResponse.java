package ca.yorku.group12.eecs4413.reservation.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import ca.yorku.group12.eecs4413.reservation.entity.MachineType;
import ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus;

public class ReservationResponse {
	
	private long id;
    private int machineId;
    private MachineType machineType;
    private Instant startTime;
    private Instant endTime;
    private BigDecimal subtotal;
    private BigDecimal taxAmount;
    private BigDecimal total;
    private String currency;
    private ReservationStatus status;
	
    public long getId() {
		return id;
	}
	
    public void setId(long id) {
		this.id = id;
	}
	
    public int getMachineId() {
		return machineId;
	}
	
    public void setMachineId(int machineId) {
		this.machineId = machineId;
	}
	
    public MachineType getMachineType() {
		return machineType;
	}
	
    public void setMachineType(MachineType machineType) {
		this.machineType = machineType;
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
	
    public BigDecimal getSubtotal() {
		return subtotal;
	}
	
    public void setSubtotal(BigDecimal subtotal) {
		this.subtotal = subtotal;
	}
	
    public BigDecimal getTaxAmount() {
		return taxAmount;
	}
	
    public void setTaxAmount(BigDecimal taxAmount) {
		this.taxAmount = taxAmount;
	}
	
    public BigDecimal getTotal() {
		return total;
	}
	
    public void setTotal(BigDecimal total) {
		this.total = total;
	}
	
    public String getCurrency() {
		return currency;
	}
	
    public void setCurrency(String currency) {
		this.currency = currency;
	}
	
    public ReservationStatus getStatus() {
		return status;
	}
	
    public void setStatus(ReservationStatus status) {
		this.status = status;
	}
}
