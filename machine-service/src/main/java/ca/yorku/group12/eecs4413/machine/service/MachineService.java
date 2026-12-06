package ca.yorku.group12.eecs4413.machine.service;

import ca.yorku.group12.eecs4413.machine.model.Machine;
import ca.yorku.group12.eecs4413.machine.model.MachineRepository;
import ca.yorku.group12.eecs4413.machine.model.MachineStatus;
import ca.yorku.group12.eecs4413.machine.model.MachineType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.time.Duration;



@Service
public class MachineService {

    private static final Logger log = LoggerFactory.getLogger(MachineService.class);

    private final MachineRepository machineRepository;
    private final ReservationClient reservationClient;
    private final ApplicationEventPublisher events;


    public MachineService(
        MachineRepository machineRepository,
        ReservationClient reservationClient,
        ApplicationEventPublisher events) {
    this.machineRepository = machineRepository;
    this.reservationClient = reservationClient;
    this.events = events;
}


    public Machine getMachine(int machineId) {
        return machineRepository.findById(machineId).map(this::reconcile).orElse(null);
    }

    public List<Machine> getAllMachines() {
        return reconcileAll(machineRepository.findAll());
    }

    public List<Machine> getAvailableMachines() {
        return reconcileAll(machineRepository.findByStatusIn(
                List.of(MachineStatus.AVAIL, MachineStatus.RES)))
                .stream()
                .filter(machine -> machine.getStatus() == MachineStatus.AVAIL)
                .toList();
    }

    public List<Machine> getMachinesByType(MachineType machineType) {
        return reconcileAll(machineRepository.findByMachineType(machineType));
    }

    public void reconcileWithSchedule() {
        reconcileAll(machineRepository.findByStatusIn(
                List.of(MachineStatus.AVAIL, MachineStatus.RES)));
    }



    public boolean updateMachineStatus(int machineId, MachineStatus status) {

        if (status == null
                || status == MachineStatus.IN_USE
                || status == MachineStatus.RES) {
            return false;
        }
    
        Machine machine = getMachine(machineId);
    
        if (machine == null
                || machine.getStatus() == MachineStatus.IN_USE
                || machine.getStatus() == MachineStatus.RES) {
            return false;
        }
    
        int updated = machineRepository.updateStatusIfCurrent(
                machineId,
                machine.getStatus(),
                status);
    
        if (updated == 0) {
            return false;
        }
    
        reservationClient.notifyReservationUpdate(machineId, status.name());
    
        return true;
    }
    
    

    public Machine createMachine(Machine machine) {
        if (machine.getStatus() == null) {
            machine.setStatus(MachineStatus.AVAIL);
        }
        return machineRepository.save(machine);
    }


    public boolean updateMachineDetails(int machineId, BigDecimal capacity, String location) {
        return machineRepository.updateDetails(machineId, capacity, location) == 1;
    }

    public boolean removeMachine(int machineId) {
        return machineRepository.deleteIfNotActive(machineId) > 0;
    }
    

    public boolean checkAvailability(
        int machineId,
        Instant startTime,
        Instant endTime) {

    if (startTime == null || endTime == null
            || !endTime.isAfter(startTime)) {
        return false;
    }

    Machine machine = getMachine(machineId);

    if (machine == null) {
        return false;
    }

    MachineStatus status = machine.getStatus();

    // Machines under maintenance or out of service
    // cannot be reserved.
    if (status == MachineStatus.MAINTENANCE
            || status == MachineStatus.OUT_OF_SERVICE) {
        return false;
    }

    // Check an active machine cycle.
    if (status == MachineStatus.IN_USE) {

        Instant now = Instant.now();

        if (machine.getCycleEndsAt() == null) {
            return false;
        }

        if (startTime.isBefore(machine.getCycleEndsAt())
                && endTime.isAfter(now)) {
            return false;
        }
    }

    // The reservation service determines whether
    // the requested time slot conflicts with another reservation.
    return reservationClient.checkReservation(
            machineId, startTime, endTime);
}



    @Transactional
    public boolean startCycle(int machineId, int duration) {
        if (duration <= 0) {
            return false;
        }

        // Find the customer whose reservation is active when the cycle starts.
        var accountId = reservationClient.findActiveAccountId(machineId);
        if (accountId.isEmpty()) {
            return false;
        }

        Instant cycleEndsAt = Instant.now().plus(Duration.ofMinutes(duration));

        int updated = machineRepository.startCycleIfReserved(
                machineId,
                MachineStatus.RES,
                MachineStatus.IN_USE,
                cycleEndsAt,
                accountId.get());

        return updated > 0;
    }

    @Transactional
    public void completeExpiredCycles() {
        Instant cutoff = Instant.now();
        for (int machineId : machineRepository.findExpiredCycleIds(MachineStatus.IN_USE, cutoff)) {
            finishCycle(machineId, cutoff);
        }
    }

    @Transactional
    public boolean completeCycle(int machineId) {
        return finishCycle(machineId, null);
    }

    private boolean finishCycle(int machineId, Instant cutoff) {
        // Lock the machine in case the timer and an admin finish the cycle together.
        Machine machine = machineRepository.findForCycleCompletion(machineId).orElse(null);
        if (machine == null || machine.getStatus() != MachineStatus.IN_USE
                || (cutoff != null && (machine.getCycleEndsAt() == null || machine.getCycleEndsAt().isAfter(cutoff)))) {
            return false;
        }

        String accountId = machine.getCycleAccountId();
        machine.setStatus(MachineStatus.AVAIL);
        machine.setCycleEndsAt(null);
        machine.setCycleAccountId(null);
        // Older cycles may have started before we saved an account ID.
        if (accountId != null) {
            events.publishEvent(new CycleCompleted(machineId, accountId));
        }
        return true;
    }

    public record CycleCompleted(int machineId, String accountId) {}

    public boolean reportMaintenance(int machineId) {

        Machine machine = getMachine(machineId);
    
        if (machine == null
                || machine.getStatus() == MachineStatus.IN_USE
                || machine.getStatus() == MachineStatus.RES) {
            return false;
        }
    
        int updated = machineRepository.updateStatusIfCurrent(
                machineId,
                machine.getStatus(),
                MachineStatus.MAINTENANCE);
    
        if (updated == 0) {
            return false;
        }
    
        reservationClient.notifyReservationUpdate(
                machineId, MachineStatus.MAINTENANCE.name());
    
        return true;
    }
    
    

    private List<Machine> reconcileAll(List<Machine> machines) {
        return machines.stream().map(this::reconcile).toList();
    }

    private Machine reconcile(Machine machine) {
        if (machine.getMachineId() == null || !followsSchedule(machine.getStatus())) {
            return machine;
        }

        return reservationClient.reservedNow(machine.getMachineId())
                .map(reserved -> applyScheduleStatus(machine, reserved))
                .orElse(machine);
    }

    private Machine applyScheduleStatus(Machine machine, boolean reserved) {
        MachineStatus desired = reserved ? MachineStatus.RES : MachineStatus.AVAIL;
        if (machine.getStatus() == desired) {
            return machine;
        }

        machine.setStatus(desired);
        Machine saved = machineRepository.save(machine);
        log.info("Machine {} is {} from the reservation schedule",
                saved.getMachineId(), desired);
        return saved;
    }

    private static boolean followsSchedule(MachineStatus status) {
        return status == MachineStatus.AVAIL || status == MachineStatus.RES;
    }


    private static boolean canBook(MachineStatus status) {
        return status == MachineStatus.AVAIL
                || status == MachineStatus.RES
                || status == MachineStatus.IN_USE;
    }
    
}
