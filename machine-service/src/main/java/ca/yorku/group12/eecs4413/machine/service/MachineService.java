package ca.yorku.group12.eecs4413.machine.service;

import ca.yorku.group12.eecs4413.machine.model.Machine;
import ca.yorku.group12.eecs4413.machine.model.MachineRepository;
import ca.yorku.group12.eecs4413.machine.model.MachineStatus;
import ca.yorku.group12.eecs4413.machine.model.MachineType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class MachineService {

	private static final Logger log = LoggerFactory.getLogger(MachineService.class);

	private final MachineRepository machineRepository;
	private final CycleSimulator cycleSimulator;
	private final ReservationClient reservationClient;
	private final CycleCompletionNotifier cycleCompletionNotifier;

	public MachineService(
			MachineRepository machineRepository,
			CycleSimulator cycleSimulator,
			ReservationClient reservationClient,
			CycleCompletionNotifier cycleCompletionNotifier) {
		this.machineRepository = machineRepository;
		this.cycleSimulator = cycleSimulator;
		this.reservationClient = reservationClient;
		this.cycleCompletionNotifier = cycleCompletionNotifier;
	}

	public Machine getMachine(int machineId) {
		return machineRepository.findById(machineId).map(this::reconcile).orElse(null);
	}

	public List<Machine> getAllMachines() {
		return reconcileAll(machineRepository.findAll());
	}

	public List<Machine> getAvailableMachines() {
		return reconcileAll(machineRepository.findByStatusIn(List.of(MachineStatus.AVAIL, MachineStatus.RES)))
				.stream()
				.filter(machine -> machine.getStatus() == MachineStatus.AVAIL)
				.toList();
	}

	public List<Machine> getMachinesByType(MachineType machineType) {
		return reconcileAll(machineRepository.findByMachineType(machineType));
	}

	public void reconcileWithSchedule() {
		reconcileAll(machineRepository.findByStatusIn(List.of(MachineStatus.AVAIL, MachineStatus.RES)));
	}

	public boolean updateMachineStatus(int machineId, MachineStatus status) {
		Machine machine = getMachine(machineId);
		if (machine == null) {
			return false;
		}

		machine.setStatus(status);
		machineRepository.save(machine);
		reservationClient.notifyReservationUpdate(machineId, status.name());
		return true;
	}

	public Machine createMachine(Machine machine) {
		if (machine.getStatus() == null) {
			machine.setStatus(MachineStatus.AVAIL);
		}
		return machineRepository.save(machine);
	}

	public boolean removeMachine(int machineId) {
		if (!machineRepository.existsById(machineId)) {
			return false;
		}
		machineRepository.deleteById(machineId);
		return true;
	}

	public boolean checkAvailability(
			int machineId,
			Instant startTime,
			Instant endTime) {
		Machine machine = getMachine(machineId);
		if (machine == null || !canBook(machine.getStatus())) {
			return false;
		}
		if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
			return false;
		}
		return reservationClient.checkReservation(machineId, startTime, endTime);
	}

	@Transactional
	public boolean startCycle(int machineId, int duration) {
		if (duration <= 0) {
			return false;
		}

		Machine machine = getMachine(machineId);
		if (machine == null || machine.getStatus() != MachineStatus.RES) {
			return false;
		}

		machine.setStatus(MachineStatus.IN_USE);
		machineRepository.save(machine);
		cycleSimulator.startCycle(machineId, duration);
		return true;
	}

	public boolean completeCycle(int machineId) {
		Machine machine = getMachine(machineId);
		if (machine == null || machine.getStatus() != MachineStatus.IN_USE) {
			return false;
		}

		machine.setStatus(MachineStatus.AVAIL);
		machineRepository.save(machine);
		reservationClient.notifyReservationUpdate(machineId, MachineStatus.AVAIL.name());
		cycleCompletionNotifier.notifyCompleted(machineId);
		return true;
	}

	public boolean reportMaintenance(int machineId) {
		Machine machine = getMachine(machineId);
		if (machine == null || machine.getStatus() == MachineStatus.IN_USE) {
			return false;
		}

		machine.setStatus(MachineStatus.MAINTENANCE);
		machineRepository.save(machine);
		reservationClient.notifyReservationUpdate(machineId, MachineStatus.MAINTENANCE.name());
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
		log.info("Machine {} is {} from the reservation schedule", saved.getMachineId(), desired);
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
