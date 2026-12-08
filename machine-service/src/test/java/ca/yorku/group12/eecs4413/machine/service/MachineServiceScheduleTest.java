package ca.yorku.group12.eecs4413.machine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ca.yorku.group12.eecs4413.machine.model.Machine;
import ca.yorku.group12.eecs4413.machine.model.MachineRepository;
import ca.yorku.group12.eecs4413.machine.model.MachineStatus;

@ExtendWith(MockitoExtension.class)
class MachineServiceScheduleTest {

	@Mock
	private MachineRepository machineRepository;

	@Mock
	private ReservationClient reservationClient;

	@Mock
	private org.springframework.context.ApplicationEventPublisher events;

	private MachineService machineService;

	@BeforeEach
	void setUp() {
		machineService = new MachineService(
				machineRepository, reservationClient, events);
	}

	@Test
	void currentReservationRemovesMachineFromAvailableList() {
		Machine machine = machine(MachineStatus.AVAIL);
		when(machineRepository.findByStatusIn(any())).thenReturn(List.of(machine));
		when(machineRepository.save(any(Machine.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(reservationClient.reservedNow(7)).thenReturn(Optional.of(true));

		assertTrue(machineService.getAvailableMachines().isEmpty());
		assertEquals(MachineStatus.RES, machine.getStatus());
		verify(machineRepository).save(machine);
	}

	@Test
	void endedReservationReturnsMachineToAvailable() {
		Machine machine = machine(MachineStatus.RES);
		when(machineRepository.findByStatusIn(any())).thenReturn(List.of(machine));
		when(machineRepository.save(any(Machine.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(reservationClient.reservedNow(7)).thenReturn(Optional.of(false));

		List<Machine> available = machineService.getAvailableMachines();

		assertEquals(List.of(machine), available);
		assertEquals(MachineStatus.AVAIL, machine.getStatus());
	}

	@Test
	void inUseMachineCanBeBookedAfterTheCurrentCycle() {
		Machine machine = machine(MachineStatus.IN_USE);
		machine.setCycleEndsAt(Instant.parse("2026-12-06T14:30:00Z"));
		when(machineRepository.findById(7)).thenReturn(Optional.of(machine));
		when(reservationClient.checkReservation(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(true);

		assertTrue(machineService.checkAvailability(
				7,
				Instant.parse("2026-12-06T15:00:00Z"),
				Instant.parse("2026-12-06T16:00:00Z")));
	}

	@Test
	void reservedMachineCanBeBookedWhenTheWindowDoesNotOverlap() {
		Machine machine = machine(MachineStatus.RES);
		when(machineRepository.findById(7)).thenReturn(Optional.of(machine));
		when(reservationClient.reservedNow(7)).thenReturn(Optional.of(true));
		when(reservationClient.checkReservation(anyInt(), any(Instant.class), any(Instant.class)))
				.thenReturn(true);

		assertTrue(machineService.checkAvailability(
				7,
				Instant.parse("2026-12-06T15:00:00Z"),
				Instant.parse("2026-12-06T16:00:00Z")));
	}

	@Test
	void startCycleUsesActiveReservationWhenMachineIsAvailable() {
		when(reservationClient.findActiveAccountId(7)).thenReturn(Optional.of("1"));
		when(machineRepository.startCycleIfIdle(eq(7), eq(MachineStatus.IN_USE), any(Instant.class), eq("1")))
				.thenReturn(1);

		assertTrue(machineService.startCycle(7, 45));
	}

	@Test
	void maintenanceMachineIsNotBookable() {
		Machine machine = machine(MachineStatus.MAINTENANCE);
		when(machineRepository.findById(7)).thenReturn(Optional.of(machine));

		assertFalse(machineService.checkAvailability(
				7,
				Instant.parse("2026-12-06T15:00:00Z"),
				Instant.parse("2026-12-06T16:00:00Z")));
	}

	private static Machine machine(MachineStatus status) {
		Machine machine = new Machine();
		machine.setMachineId(7);
		machine.setStatus(status);
		return machine;
	}
}
