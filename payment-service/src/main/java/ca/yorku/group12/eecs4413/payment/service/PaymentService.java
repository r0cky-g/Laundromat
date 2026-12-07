package ca.yorku.group12.eecs4413.payment.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ca.yorku.group12.eecs4413.payment.client.ReservationClient;
import ca.yorku.group12.eecs4413.payment.dto.PaymentRequest;
import ca.yorku.group12.eecs4413.payment.dto.ReservationViewDTO;
import ca.yorku.group12.eecs4413.payment.entity.Payment;
import ca.yorku.group12.eecs4413.payment.entity.PaymentStatus;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.BadRequestException;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.ConflictException;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.NotFoundException;
import ca.yorku.group12.eecs4413.payment.repository.PaymentRepository;

@Service
public class PaymentService {

	private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

	private final PaymentRepository repo;
	private final ReservationClient reservations;

	public PaymentService(PaymentRepository repo, ReservationClient reservations) {
		this.repo = repo;
		this.reservations = reservations;
	}

	/** accountId comes from the JWT, never from the request body. */
	public Payment createPayment(String accountId, PaymentRequest req, String bearerToken) {
		 ReservationViewDTO r = reservations.get(req.getReservationId(), bearerToken);
		 
		 // Check if reservation exists before processing payment (FR-33)
		 if (r == null) {
			 throw new NotFoundException("Reservation " + req.getReservationId() + " not found");
		 }
		 if (r.getTotal() == null || r.getTotal().compareTo(BigDecimal.ZERO) <= 0) {
			 throw new BadRequestException("Payment amount must be greater than zero");
		 }

		PaymentStatus outcome = req.getSimulatedOutcome() == null
				? PaymentStatus.SUCCESS
				: PaymentStatus.valueOf(req.getSimulatedOutcome());

		if (outcome == PaymentStatus.SUCCESS) {
			var existing = repo.findByReservationIdAndStatus(req.getReservationId(), PaymentStatus.SUCCESS);
			if (existing.isPresent()) {
				// Confirm may have failed after the SUCCESS row committed. Retry confirm
				// instead of 409 so expiry cannot cancel a paid pending reservation.
				if ("PENDING_PAYMENT".equals(r.getStatus())) {
					confirmReservation(req.getReservationId());
					return existing.get();
				}
				throw new ConflictException("Reservation is already paid");
			}
		    if (!"PENDING_PAYMENT".equals(r.getStatus()))
		        throw new ConflictException("Reservation is " + r.getStatus());
		}

		Payment payment = new Payment();
		payment.setAccountId(accountId);
		payment.setReservationId(req.getReservationId());
		payment.setAmount(r.getTotal());
		payment.setCurrency(r.getCurrency());  
		payment.setStatus(outcome);

		Payment saved;
		try {
			// Commit the payment row before calling reservation-service so a confirm
			// timeout cannot roll back a SUCCESS payment that already confirmed the slot.
			saved = repo.saveAndFlush(payment); // every attempt is recorded (FR-35)
		} catch (DataIntegrityViolationException e) {
			// The unique index caught a concurrent second SUCCESS for the same reservation.
			throw new ConflictException("Reservation is already paid");
		}
		log.info("Payment {} recorded for reservation {}: {}",
				saved.getPaymentId(), saved.getReservationId(), saved.getStatus());

		if (saved.getStatus() == PaymentStatus.SUCCESS) {
			confirmReservation(saved.getReservationId());
		}

		return saved;
	}

	private void confirmReservation(Long reservationId) {
		try {
			reservations.confirm(reservationId);
		} catch (RuntimeException first) {
			log.warn("Confirm failed for reservation {}, retrying", reservationId);
			reservations.confirm(reservationId);
		}
	}

	public List<Payment> getAllPayments() {
		return repo.findAll();
	}

	public Payment getPayment(Long id) {
		return repo.findById(id).orElseThrow(() -> new NotFoundException("Payment " + id + " not found"));
	}

	@Transactional
	public Payment refundPayment(Long id) {
		// Check the payment status while the database row is locked.
		Payment payment = repo.findForRefund(id)
				.orElseThrow(() -> new NotFoundException("Payment " + id + " not found"));
		if (payment.getStatus() != PaymentStatus.SUCCESS) {
			throw new ConflictException("Only SUCCESS payments can be refunded");
		}
		payment.setStatus(PaymentStatus.REFUNDED);
		payment.setRefundedAt(LocalDateTime.now());
		Payment saved = repo.save(payment);
		log.info("Payment {} refunded", saved.getPaymentId());
		return saved;
	}
}
