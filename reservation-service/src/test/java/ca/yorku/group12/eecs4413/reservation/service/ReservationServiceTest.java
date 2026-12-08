package ca.yorku.group12.eecs4413.reservation.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import ca.yorku.group12.eecs4413.reservation.client.MachineClient;
import ca.yorku.group12.eecs4413.reservation.dto.MachineReservationDTO;
import ca.yorku.group12.eecs4413.reservation.dto.MachineStatus;
import ca.yorku.group12.eecs4413.reservation.dto.MachineViewDTO;
import ca.yorku.group12.eecs4413.reservation.dto.request.CreateReservationRequest;
import ca.yorku.group12.eecs4413.reservation.dto.response.ReservationResponse;
import ca.yorku.group12.eecs4413.reservation.dto.response.UserReservationsResponse;
import ca.yorku.group12.eecs4413.reservation.entity.Reservation;
import ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus;
import ca.yorku.group12.eecs4413.reservation.exception.BadRequestException;
import ca.yorku.group12.eecs4413.reservation.exception.ConflictException;
import ca.yorku.group12.eecs4413.reservation.exception.NotFoundException;
import ca.yorku.group12.eecs4413.reservation.mapper.ReservationMapper;
import ca.yorku.group12.eecs4413.reservation.model.Price;
import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;


class ReservationServiceTest {

	ReservationRepository repo = mock(ReservationRepository.class);
	ReservationMapper mapper = mock(ReservationMapper.class);
	MachineClient machineClient = mock(MachineClient.class);
	PricingService pricing = mock(PricingService.class);
    ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
	ReservationService service = new ReservationService(repo, mapper, machineClient, pricing, events);

	// A start time that is in the future and exactly on the hour in UTC,
	// which is also on the hour in Toronto (whole-hour offsets).
	Instant start = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.DAYS).plus(10, ChronoUnit.HOURS);
	Instant end = start.plus(1, ChronoUnit.HOURS);

	@BeforeEach
	void setUp() {
		// The mapper copies the status, so grouping tests can check which list an item landed in.
		when(mapper.toResponse(any(Reservation.class))).thenAnswer(i -> {
			Reservation r = i.getArgument(0);
			ReservationResponse resp = new ReservationResponse();
			resp.setStatus(r.getStatus());
			return resp;
		});
		when(repo.saveAndFlush(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));
		when(pricing.quote(any(), any())).thenReturn(
				new Price(new BigDecimal("5.00"), 13, new BigDecimal("0.65"), new BigDecimal("5.65"), "CAD"));
		when(machineClient.findById(3)).thenReturn(Optional.of(machine(MachineStatus.AVAIL)));
	}

	// ---------- helpers ----------

	private MachineViewDTO machine(MachineStatus status) {
		MachineViewDTO m = new MachineViewDTO();
		m.setId(3);
		m.setStatus(status);
		return m;
	}

	private MachineStatus nonAvailableStatus() {
		return MachineStatus.MAINTENANCE;
	}

	private CreateReservationRequest request(Instant s, Instant e) {
		CreateReservationRequest r = new CreateReservationRequest();
		r.setMachineId(3);
		r.setStartTime(s);
		r.setEndTime(e);
		return r;
	}

	private Reservation reservation(String accountId, ReservationStatus status, Instant startTime) {
		Reservation r = new Reservation();
		r.setAccountId(accountId);
		r.setStatus(status);
		r.setStartTime(startTime);
		return r;
	}

	// ---------- getMachineSchedule ----------

	@Test
	void machineScheduleQueriesConfirmedReservationsOnly() {
		List<Reservation> found = List.of(reservation("C1", ReservationStatus.CONFIRMED, start));
		List<MachineReservationDTO> dtos = List.of(new MachineReservationDTO());
		when(repo.findByMachineIdAndStatusOrderByStartTimeDesc(3, ReservationStatus.CONFIRMED)).thenReturn(found);
		when(mapper.machineReservetoDtoList(found)).thenReturn(dtos);

		assertSame(dtos, service.getMachineSchedule(3));
	}

	@Test
	void machineScheduleIsEmptyWhenNoReservations() {
		when(repo.findByMachineIdAndStatusOrderByStartTimeDesc(9, ReservationStatus.CONFIRMED)).thenReturn(List.of());
		when(mapper.machineReservetoDtoList(List.of())).thenReturn(List.of());

		assertTrue(service.getMachineSchedule(9).isEmpty());
	}

	// ---------- getUserReservation ----------

	@Test
	void ownerCanGetTheirReservation() {
		when(repo.findById(1L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.CONFIRMED, start)));

		ReservationResponse resp = service.getUserReservation(1L, "C1001");

		assertEquals(ReservationStatus.CONFIRMED, resp.getStatus());
	}

	@Test
	void otherUsersReservationLooksLikeNotFound() {
		when(repo.findById(1L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.CONFIRMED, start)));

		assertThrows(NotFoundException.class, () -> service.getUserReservation(1L, "C2002"));
	}

	@Test
	void missingReservationIsNotFound() {
		when(repo.findById(99L)).thenReturn(Optional.empty());

		assertThrows(NotFoundException.class, () -> service.getUserReservation(99L, "C1001"));
	}

	// ---------- listing and grouping ----------

	@Test
	void myReservationsAreGroupedByStatus() {
		when(repo.findByAccountIdOrderByStartTimeDesc("C1001")).thenReturn(List.of(
				reservation("C1001", ReservationStatus.PENDING_PAYMENT, start),
				reservation("C1001", ReservationStatus.CONFIRMED, start),
				reservation("C1001", ReservationStatus.CONFIRMED, start),
				reservation("C1001", ReservationStatus.FINISHED, start)));

		UserReservationsResponse resp = service.listMyReservations("C1001");

		assertEquals(1, resp.getPending().size());
		assertEquals(2, resp.getConfirmed().size());
		assertEquals(0, resp.getCancelled().size());
		assertEquals(1, resp.getFinished().size());
	}

	@Test
	void listsAreEmptyNotNullWhenUserHasNoReservations() {
		when(repo.findByAccountIdOrderByStartTimeDesc("C1001")).thenReturn(List.of());

		UserReservationsResponse resp = service.listMyReservations("C1001");

		assertNotNull(resp.getPending());
		assertNotNull(resp.getConfirmed());
		assertNotNull(resp.getCancelled());
		assertNotNull(resp.getFinished());
		assertTrue(resp.getPending().isEmpty());
	}

	@Test
	void listAllReservationsGroupsEveryUsersReservations() {
		when(repo.findAllByOrderByStartTimeDesc()).thenReturn(List.of(
				reservation("C1", ReservationStatus.CANCELLED, start),
				reservation("C2", ReservationStatus.CANCELLED, start),
				reservation("C3", ReservationStatus.PENDING_PAYMENT, start)));

		UserReservationsResponse resp = service.listAllReservations();

		assertEquals(2, resp.getCancelled().size());
		assertEquals(1, resp.getPending().size());
		assertTrue(resp.getConfirmed().isEmpty());
		assertTrue(resp.getFinished().isEmpty());
	}

	// ---------- createReservation ----------

	@Test
	void createSavesPendingReservationWithServerSideValues() {
		service.createReservation("C1001", request(start, end));

		ArgumentCaptor<Reservation> captor = ArgumentCaptor.forClass(Reservation.class);
		verify(repo).saveAndFlush(captor.capture());
		Reservation saved = captor.getValue();

		assertEquals("C1001", saved.getAccountId());
		assertEquals(ReservationStatus.PENDING_PAYMENT, saved.getStatus());
		assertEquals(3, saved.getMachineId());
		assertEquals(start, saved.getStartTime());
		assertEquals(end, saved.getEndTime());
		assertEquals(new BigDecimal("5.00"), saved.getSubtotal());
		assertEquals(new BigDecimal("0.65"), saved.getTaxAmount());
		assertEquals(new BigDecimal("5.65"), saved.getTotal());
		assertEquals("CAD", saved.getCurrency());
	}

	@Test
	void createReturnsMappedResponse() {
		ReservationResponse resp = service.createReservation("C1001", request(start, end));

		assertEquals(ReservationStatus.PENDING_PAYMENT, resp.getStatus());
	}

	@Test
	void createRejectsEndNotAfterStart() {
		assertThrows(BadRequestException.class, () -> service.createReservation("C1001", request(start, start)));
		assertThrows(BadRequestException.class, () -> service.createReservation("C1001", request(end, start)));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createRejectsStartInThePast() {
		Instant pastStart = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);

		assertThrows(BadRequestException.class,
				() -> service.createReservation("C1001", request(pastStart, pastStart.plus(1, ChronoUnit.HOURS))));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createRejectsDurationUnderThirtyMinutes() {
		// Aligned start, but the end is only 29 minutes later (also misaligned),
		// so use a start/end pair that is aligned yet too short is impossible: 30 min is the minimum step.
		Instant tooShortEnd = start.plus(Duration.ofMinutes(29));

		assertThrows(BadRequestException.class, () -> service.createReservation("C1001", request(start, tooShortEnd)));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createAcceptsExactlyThirtyMinutes() {
		assertDoesNotThrow(() -> service.createReservation("C1001", request(start, start.plus(Duration.ofMinutes(30)))));
	}

	@Test
	void createRejectsMisalignedStart() {
		Instant misaligned = start.plus(Duration.ofMinutes(10));

		assertThrows(BadRequestException.class,
				() -> service.createReservation("C1001", request(misaligned, misaligned.plus(1, ChronoUnit.HOURS))));
	}

	@Test
	void createRejectsMisalignedEnd() {
		assertThrows(BadRequestException.class,
				() -> service.createReservation("C1001", request(start, start.plus(Duration.ofMinutes(75)))));
	}

	@Test
	void createRejectsStartWithStraySeconds() {
		Instant withSeconds = start.plusSeconds(15);

		assertThrows(BadRequestException.class,
				() -> service.createReservation("C1001", request(withSeconds, withSeconds.plus(1, ChronoUnit.HOURS))));
	}

	@Test
	void createRejectsUnknownMachine() {
		when(machineClient.findById(3)).thenReturn(Optional.empty());

		assertThrows(NotFoundException.class, () -> service.createReservation("C1001", request(start, end)));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createRejectsUnavailableMachine() {
		when(machineClient.findById(3)).thenReturn(Optional.of(machine(nonAvailableStatus())));

		assertThrows(ConflictException.class, () -> service.createReservation("C1001", request(start, end)));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createAllowsReservedMachineWhenSlotDoesNotOverlap() {
		when(machineClient.findById(3)).thenReturn(Optional.of(machine(MachineStatus.RES)));

		assertDoesNotThrow(() -> service.createReservation("C1001", request(start, end)));
		verify(repo).saveAndFlush(any(Reservation.class));
	}

	@Test
	void createAllowsInUseMachineAfterTheCurrentCycle() {
		MachineViewDTO inUse = machine(MachineStatus.IN_USE);
		inUse.setCycleEndsAt(Instant.now().plus(20, ChronoUnit.MINUTES));
		when(machineClient.findById(3)).thenReturn(Optional.of(inUse));

		assertDoesNotThrow(() -> service.createReservation("C1001", request(start, end)));
		verify(repo).saveAndFlush(any(Reservation.class));
	}

	@Test
	void createRejectsInUseMachineWhenSlotOverlapsTheCycle() {
		MachineViewDTO inUse = machine(MachineStatus.IN_USE);
		inUse.setCycleEndsAt(start.plus(15, ChronoUnit.MINUTES));
		when(machineClient.findById(3)).thenReturn(Optional.of(inUse));

		assertThrows(ConflictException.class, () -> service.createReservation("C1001", request(start, end)));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createRejectsKnownOverlapBeforeInserting() {
		when(repo.hasOverlappingReservation(3, start, end)).thenReturn(true);

		ConflictException error = assertThrows(ConflictException.class,
				() -> service.createReservation("C1001", request(start, end)));

		assertEquals("That time slot is already booked", error.getMessage());
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void createTurnsExclusionViolationIntoConflict() {
		when(repo.saveAndFlush(any(Reservation.class))).thenThrow(
				new DataIntegrityViolationException("overlap", new SQLException("overlap", "23P01")));

		ConflictException e = assertThrows(ConflictException.class,
				() -> service.createReservation("C1001", request(start, end)));
		assertEquals("That time slot is already booked", e.getMessage());
	}

	@Test
	void createRethrowsOtherIntegrityViolations() {
		when(repo.saveAndFlush(any(Reservation.class))).thenThrow(
				new DataIntegrityViolationException("other", new SQLException("other", "23514")));

		assertThrows(DataIntegrityViolationException.class,
				() -> service.createReservation("C1001", request(start, end)));
	}

	// ---------- confirmAfterPayment ----------

	@Test
	void confirmSucceedsWhenReservationWasPending() {
		when(repo.confirmIfPending(5L)).thenReturn(1);
        when(repo.findById(5L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.CONFIRMED, start)));

		assertDoesNotThrow(() -> service.confirmAfterPayment(5L));
        verify(events).publishEvent(any(ReservationService.ReservationConfirmed.class));
		verify(repo).findById(5L);
	}

	@Test
	void confirmIsIdempotentWhenAlreadyConfirmed() {
		when(repo.confirmIfPending(5L)).thenReturn(0);
		when(repo.findById(5L)).thenReturn(Optional.of(reservation("C1", ReservationStatus.CONFIRMED, start)));

		assertDoesNotThrow(() -> service.confirmAfterPayment(5L));
	}

	@Test
	void confirmFailsWhenReservationWasCancelled() {
		when(repo.confirmIfPending(5L)).thenReturn(0);
		when(repo.findById(5L)).thenReturn(Optional.of(reservation("C1", ReservationStatus.CANCELLED, start)));

		assertThrows(ConflictException.class, () -> service.confirmAfterPayment(5L));
	}

	@Test
	void confirmFailsWhenReservationWasFinished() {
		when(repo.confirmIfPending(5L)).thenReturn(0);
		when(repo.findById(5L)).thenReturn(Optional.of(reservation("C1", ReservationStatus.FINISHED, start)));

		assertThrows(ConflictException.class, () -> service.confirmAfterPayment(5L));
	}

	@Test
	void confirmFailsWhenReservationDoesNotExist() {
		when(repo.confirmIfPending(5L)).thenReturn(0);
		when(repo.findById(5L)).thenReturn(Optional.empty());

		assertThrows(NotFoundException.class, () -> service.confirmAfterPayment(5L));
	}

	// ---------- cancel ----------

	@Test
	void cancelSucceedsForOwnersFutureReservation() {
		Reservation pending = reservation("C1001", ReservationStatus.CONFIRMED, start);
		Reservation cancelled = reservation("C1001", ReservationStatus.CANCELLED, start);
		when(repo.findById(1L)).thenReturn(Optional.of(pending), Optional.of(cancelled));
		when(repo.cancelIfActive(1L)).thenReturn(1);

		ReservationResponse resp = service.cancel(1L, "C1001");

		assertEquals(ReservationStatus.CANCELLED, resp.getStatus());
		verify(repo).cancelIfActive(1L);
        verify(events).publishEvent(any(ReservationService.ReservationCancelled.class));
	}

	@Test
	void cancelOfSomeoneElsesReservationIsNotFound() {
		when(repo.findById(1L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.CONFIRMED, start)));

		assertThrows(NotFoundException.class, () -> service.cancel(1L, "C2002"));
		verify(repo, never()).cancelIfActive(anyLong());
	}

	@Test
	void cancelOfMissingReservationIsNotFound() {
		when(repo.findById(1L)).thenReturn(Optional.empty());

		assertThrows(NotFoundException.class, () -> service.cancel(1L, "C1001"));
	}

	@Test
	void cancelIsIdempotentWhenAlreadyCancelled() {
		when(repo.findById(1L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.CANCELLED, start)));

		ReservationResponse resp = service.cancel(1L, "C1001");

		assertEquals(ReservationStatus.CANCELLED, resp.getStatus());
		verify(repo, never()).cancelIfActive(anyLong());
        org.mockito.Mockito.verifyNoInteractions(events);
	}

	@Test
	void cancelRejectsFinishedReservation() {
		when(repo.findById(1L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.FINISHED, start)));

		assertThrows(ConflictException.class, () -> service.cancel(1L, "C1001"));
		verify(repo, never()).cancelIfActive(anyLong());
	}

	@Test
	void cancelRejectsReservationThatAlreadyStarted() {
		Instant alreadyStarted = Instant.now().minus(10, ChronoUnit.MINUTES);
		when(repo.findById(1L)).thenReturn(Optional.of(reservation("C1001", ReservationStatus.CONFIRMED, alreadyStarted)));

		assertThrows(ConflictException.class, () -> service.cancel(1L, "C1001"));
		verify(repo, never()).cancelIfActive(anyLong());
	}

	@Test
	void cancelLosingRaceToAnotherCancelStillSucceeds() {
		Reservation before = reservation("C1001", ReservationStatus.CONFIRMED, start);
		Reservation after = reservation("C1001", ReservationStatus.CANCELLED, start);
		when(repo.findById(1L)).thenReturn(Optional.of(before), Optional.of(after), Optional.of(after));
		when(repo.cancelIfActive(1L)).thenReturn(0);

		ReservationResponse resp = service.cancel(1L, "C1001");

		assertEquals(ReservationStatus.CANCELLED, resp.getStatus());
	}

	@Test
	void cancelLosingRaceToAnotherStatusChangeIsConflict() {
		Reservation before = reservation("C1001", ReservationStatus.CONFIRMED, start);
		Reservation after = reservation("C1001", ReservationStatus.FINISHED, start);
		when(repo.findById(1L)).thenReturn(Optional.of(before), Optional.of(after));
		when(repo.cancelIfActive(1L)).thenReturn(0);

		assertThrows(ConflictException.class, () -> service.cancel(1L, "C1001"));
	}

	@Test
	void expireUnpaidCancelsPendingAndPublishesEvent() {
		Reservation stale = reservation("C1001", ReservationStatus.PENDING_PAYMENT, start);
		stale.setMachineId(3);
		stale.setEndTime(end);
		org.springframework.test.util.ReflectionTestUtils.setField(stale, "id", 9L);
		when(repo.findByStatusAndCreatedAtLessThanEqual(eq(ReservationStatus.PENDING_PAYMENT), any(Instant.class)))
				.thenReturn(List.of(stale));
		when(repo.cancelIfPending(9L)).thenReturn(1);

		assertEquals(1, service.expireUnpaid(Instant.now()));
		verify(events).publishEvent(any(ReservationService.ReservationCancelled.class));
	}

	@Test
	void expireUnpaidDoesNotNotifyWhenPaymentWasConfirmed() {
		Reservation stale = reservation("C1001", ReservationStatus.PENDING_PAYMENT, start);
		org.springframework.test.util.ReflectionTestUtils.setField(stale, "id", 9L);
		when(repo.findByStatusAndCreatedAtLessThanEqual(eq(ReservationStatus.PENDING_PAYMENT), any(Instant.class)))
				.thenReturn(List.of(stale));
		when(repo.cancelIfPending(9L)).thenReturn(0);

		assertEquals(0, service.expireUnpaid(Instant.now()));
		verify(events, never()).publishEvent(any());
	}

	@Test
	void expireUnpaidDoesNothingWhenNoneAreStale() {
		when(repo.findByStatusAndCreatedAtLessThanEqual(eq(ReservationStatus.PENDING_PAYMENT), any(Instant.class)))
				.thenReturn(List.of());

		assertEquals(0, service.expireUnpaid(Instant.now()));
		verify(events, never()).publishEvent(any());
	}
}