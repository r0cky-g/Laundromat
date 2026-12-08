package ca.yorku.group12.eecs4413.reservation.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import ca.yorku.group12.eecs4413.reservation.entity.Reservation;
import ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {
	List<Reservation> findAllByOrderByStartTimeDesc();
	
	List<Reservation> findByAccountIdOrderByStartTimeDesc(String accountId);
	
	List<Reservation> findByMachineIdAndStatusOrderByStartTimeDesc(int machineId, ReservationStatus status);

	// Find a reservation whose time slot contains the current time.
	Optional<Reservation> findFirstByMachineIdAndStatusAndStartTimeLessThanEqualAndEndTimeGreaterThanOrderByStartTimeDesc(
            int machineId, ReservationStatus status, Instant atOrAfterStart, Instant beforeEnd);

    @Query(value = """
            SELECT EXISTS (
                SELECT 1 FROM reservations
                WHERE machine_id = :machineId
                  AND status IN ('PENDING_PAYMENT', 'CONFIRMED')
                  AND tstzrange(start_time, end_time, '[)') &&
                      tstzrange(CAST(:startTime AS timestamptz), CAST(:endTime AS timestamptz), '[)')
            )
            """, nativeQuery = true)
    boolean hasOverlappingReservation(@Param("machineId") int machineId,
            @Param("startTime") Instant startTime, @Param("endTime") Instant endTime);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE reservations SET status = 'CONFIRMED'
            WHERE id = :id AND status = 'PENDING_PAYMENT'
            """, nativeQuery = true)
    int confirmIfPending(@Param("id") long id);

    @Transactional
    // Only a pending or confirmed reservation can be cancelled.
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE reservations SET status = 'CANCELLED'
            WHERE id = :id AND status IN ('PENDING_PAYMENT', 'CONFIRMED')
            """, nativeQuery = true)
    int cancelIfActive(@Param("id") long id);

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query(value = """
            UPDATE reservations SET status = 'CANCELLED'
            WHERE id = :id AND status = 'PENDING_PAYMENT'
            """, nativeQuery = true)
    int cancelIfPending(@Param("id") long id);

    @Transactional
    @Modifying
    @Query(value = """
            UPDATE reservations SET status = 'FINISHED'
            WHERE status = 'CONFIRMED' AND end_time <= :now
            """, nativeQuery = true)
    int finishPast(@Param("now") Instant now);

    List<Reservation> findByStatusAndCreatedAtLessThanEqual(ReservationStatus status, Instant cutoff);
}
