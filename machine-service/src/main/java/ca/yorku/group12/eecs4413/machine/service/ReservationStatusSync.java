package ca.yorku.group12.eecs4413.machine.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationStatusSync {

	private final MachineService machineService;

	public ReservationStatusSync(MachineService machineService) {
		this.machineService = machineService;
	}

	@Scheduled(initialDelay = 5_000, fixedDelay = 20_000)
	public void syncReservedMachines() {
		machineService.reconcileWithSchedule();
	}
}
