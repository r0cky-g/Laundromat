package ca.yorku.group12.eecs4413.reservation.repository;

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
	List<Reservation> findByAccountIdAndStatusOrderByStartTimeDesc(String accountId, ReservationStatus status);
	
	List<Reservation> findByMachineIdAndStatusOrderByStartTimeDesc(int machineId, ReservationStatus status);

	@Transactional
	@Modifying
	@Query("""
	    UPDATE Reservation r
	       SET r.status = com.example.ReservationStatus.CONFIRMED
	     WHERE r.id = :id
	       AND r.status = com.example.ReservationStatus.PENDING_PAYMENT
	    """)
	int confirmIfPending(@Param("id") long id);
}
