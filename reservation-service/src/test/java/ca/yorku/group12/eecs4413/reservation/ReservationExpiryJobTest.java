package ca.yorku.group12.eecs4413.reservation;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;
import ca.yorku.group12.eecs4413.reservation.scheduler.ReservationExpiryJob;

class ReservationExpiryJobTest {

    ReservationRepository repo = mock(ReservationRepository.class);

    @Test
    void cutoffIsTwoMinutesBeforeNow() {
        ReservationExpiryJob job = new ReservationExpiryJob(repo);
        when(repo.expireStalePending(any(Instant.class))).thenReturn(1);

        Instant before = Instant.now();
        job.expireStale();
        Instant after = Instant.now();

        ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);
        verify(repo).expireStalePending(captor.capture());
        Instant cutoff = captor.getValue();

        assertFalse(cutoff.isBefore(before.minus(Duration.ofMinutes(2))));
        assertFalse(cutoff.isAfter(after.minus(Duration.ofMinutes(2))));
    }

    @Test
    void doesNotFailWhenNothingExpired() {
        ReservationExpiryJob job = new ReservationExpiryJob(repo);
        when(repo.expireStalePending(any(Instant.class))).thenReturn(0);

        assertDoesNotThrow(job::expireStale);
    }

    @Test
    void repositoryFailurePropagates() {
        ReservationExpiryJob job = new ReservationExpiryJob(repo);
        when(repo.expireStalePending(any(Instant.class))).thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, job::expireStale);
    }
}
