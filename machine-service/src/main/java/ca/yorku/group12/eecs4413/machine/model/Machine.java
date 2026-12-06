
package ca.yorku.group12.eecs4413.machine.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

@Entity
@Table(name = "machines")
public class Machine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "machine_id")
    private Integer machineId;

    @Enumerated(EnumType.STRING)
    @Column(name = "machine_type")
    private MachineType machineType;

    @Column(precision = 10, scale = 2)
    private BigDecimal capacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private MachineStatus status;

    private String location;

    @Column(name = "bought_in")
    private LocalDateTime boughtIn;

    @Column(name = "cycle_ends_at")
    private Instant cycleEndsAt;

    // Keep the account that started the cycle for the completion email.
    @Column(name = "cycle_account_id", length = 20)
    private String cycleAccountId;

    public Machine() {
    }

    public Integer getMachineId() {
        return machineId;
    }

    public void setMachineId(Integer machineId) {
        this.machineId = machineId;
    }

    @JsonProperty("id")
    public Integer getMachineIdentifier() {
        return machineId;
    }

    @JsonProperty("id")
    public void setMachineIdentifier(Integer id) {
        this.machineId = id;
    }

    public MachineType getMachineType() {
        return machineType;
    }

    public void setMachineType(MachineType machineType) {
        this.machineType = machineType;
    }

    @JsonProperty("type")
    public MachineType getMachineTypeCode() {
        return machineType;
    }

    @JsonProperty("type")
    public void setMachineTypeCode(MachineType type) {
        this.machineType = type;
    }

    public BigDecimal getCapacity() {
        return capacity;
    }

    public void setCapacity(BigDecimal capacity) {
        this.capacity = capacity;
    }

    public MachineStatus getStatus() {
        return status;
    }

    public void setStatus(MachineStatus status) {
        this.status = status;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    @JsonIgnore
    public String getCycleAccountId() {
        return cycleAccountId;
    }

    public void setCycleAccountId(String cycleAccountId) {
        this.cycleAccountId = cycleAccountId;
    }

    public LocalDateTime getBoughtIn() {
        return boughtIn;
    }

    public void setBoughtIn(LocalDateTime boughtIn) {
        this.boughtIn = boughtIn;
    }

    public Instant getCycleEndsAt() {
        return cycleEndsAt;
    }

    public void setCycleEndsAt(Instant cycleEndsAt) {
        this.cycleEndsAt = cycleEndsAt;
    }
}
