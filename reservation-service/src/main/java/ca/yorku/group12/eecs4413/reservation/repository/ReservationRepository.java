package ca.yorku.group12.eecs4413.reservation.repository;

import java.time.Instant;
import java.util.List;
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

	@Transactional
	@Modifying
	@Query("""
	    UPDATE Reservation r
	       SET r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.CONFIRMED
	     WHERE r.id = :id
	       AND r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.PENDING_PAYMENT
	    """)
	int confirmIfPending(@Param("id") long id);
	
	@Transactional
	@Modifying
	@Query("""
	    UPDATE Reservation r
	       SET r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.CANCELLED
	     WHERE r.id = :id
	       AND r.status IN (ca.yorku.group12.eecs4413.reservation.entity.PENDING_PAYMENT,
	                        ca.yorku.group12.eecs4413.reservation.entity.CONFIRMED)
	    """)
	int cancelIfActive(@Param("id") long id);
	
	@Transactional
	@Modifying
	@Query("""
	    UPDATE Reservation r
	       SET r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.FINISHED
	     WHERE r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.CONFIRMED
	       AND r.endTime <= :now
	    """)
	int finishPast(@Param("now") Instant now);
	
	@Transactional
	@Modifying
	@Query("""
	    UPDATE Reservation r
	       SET r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.CANCELLED
	     WHERE r.status = ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus.PENDING_PAYMENT
	       AND r.createdAt <= :cutoff
	    """)
	int expireStalePending(@Param("cutoff") Instant cutoff);
}
