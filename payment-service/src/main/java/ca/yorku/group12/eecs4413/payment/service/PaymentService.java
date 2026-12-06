package ca.yorku.group12.eecs4413.payment.service;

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
	@Transactional
	public Payment createPayment(String accountId, PaymentRequest req, String bearerToken) {
		 ReservationViewDTO r = reservations.get(req.getReservationId(), bearerToken);
		 
		 // Check if reservation exists before processing payment (FR-33)
		 if (r == null) {
			 throw new NotFoundException("Reservation " + req.getReservationId() + " not found");
		 }

		PaymentStatus outcome = req.getSimulatedOutcome() == null
				? PaymentStatus.SUCCESS
				: PaymentStatus.valueOf(req.getSimulatedOutcome());

		if (outcome == PaymentStatus.SUCCESS) {
		    if (repo.existsByReservationIdAndStatus(req.getReservationId(), PaymentStatus.SUCCESS))
		        throw new ConflictException("Reservation is already paid");
		    if (!"PENDING_PAYMENT".equals(r.getStatus()))
		        throw new ConflictException("Reservation is " + r.getStatus());
		}

		Payment payment = new Payment();
		payment.setAccountId(accountId);
		payment.setReservationId(req.getReservationId());
		payment.setAmount(r.getTotal());
		payment.setCurrency(r.getCurrency());  
		payment.setStatus(outcome);

		try {
			Payment saved = repo.saveAndFlush(payment); // every attempt is recorded (FR-35)
			log.info("Payment {} recorded for reservation {}: {}",
					saved.getPaymentId(), saved.getReservationId(), saved.getStatus());
			
			 if (saved.getStatus() == PaymentStatus.SUCCESS) {
		            reservations.confirm(saved.getReservationId());
		        }
			
			return saved;
		} catch (DataIntegrityViolationException e) {
			// The unique index caught a concurrent second SUCCESS for the same reservation.
			throw new ConflictException("Reservation is already paid");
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
