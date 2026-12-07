package ca.yorku.group12.eecs4413.payment.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import ca.yorku.group12.eecs4413.payment.entity.Payment;
import ca.yorku.group12.eecs4413.payment.entity.PaymentStatus;
import jakarta.persistence.LockModeType;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

	boolean existsByReservationIdAndStatus(Long reservationId, PaymentStatus status);

	Optional<Payment> findByReservationIdAndStatus(Long reservationId, PaymentStatus status);

	// Lock the payment so two admins cannot refund it at the same time.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select payment from Payment payment where payment.paymentId = :id")
	Optional<Payment> findForRefund(@Param("id") Long id);
}
