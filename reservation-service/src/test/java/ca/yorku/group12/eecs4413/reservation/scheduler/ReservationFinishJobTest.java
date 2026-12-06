package ca.yorku.group12.eecs4413.reservation.scheduler;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;

class ReservationFinishJobTest {

	ReservationRepository repo = mock(ReservationRepository.class);
	ReservationFinishJob job = new ReservationFinishJob(repo);

	@Test
	void finishPastAsksRepositoryToFinishReservationsEndingBeforeNow() {
		when(repo.finishPast(any(Instant.class))).thenReturn(2);

		Instant before = Instant.now();
		job.finishPast();
		Instant after = Instant.now();

		ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);
		verify(repo).finishPast(captor.capture());
		assertFalse(captor.getValue().isBefore(before));
		assertFalse(captor.getValue().isAfter(after));
	}

	@Test
	void finishPastDoesNotFailWhenNothingToFinish() {
		when(repo.finishPast(any(Instant.class))).thenReturn(0);
		assertDoesNotThrow(() -> job.finishPast());
	}
}