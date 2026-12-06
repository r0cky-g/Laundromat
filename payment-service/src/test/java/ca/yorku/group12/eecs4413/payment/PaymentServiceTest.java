package ca.yorku.group12.eecs4413.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ca.yorku.group12.eecs4413.payment.client.ReservationClient;
import ca.yorku.group12.eecs4413.payment.dto.PaymentRequest;
import ca.yorku.group12.eecs4413.payment.dto.ReservationViewDTO;
import ca.yorku.group12.eecs4413.payment.entity.Payment;
import ca.yorku.group12.eecs4413.payment.entity.PaymentStatus;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.ConflictException;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.NotFoundException;
import ca.yorku.group12.eecs4413.payment.repository.PaymentRepository;
import ca.yorku.group12.eecs4413.payment.service.PaymentService;

/**
 * Unit tests for the business rules in PaymentService.
 * No database, Tomcat or Spring: the repository and the Reservation client are mocks (fake objects).
 */
class PaymentServiceTest {

	PaymentRepository repo = mock(PaymentRepository.class);
	ReservationClient reservations = mock(ReservationClient.class);
	PaymentService service = new PaymentService(repo, reservations);

	@BeforeEach
	void setUp() {
		// Default fake behaviour: reservation 1001 exists and is awaiting payment,
		// and saving returns the same object.
		when(reservations.get(any(), any())).thenReturn(reservation("PENDING_PAYMENT"));
		when(repo.saveAndFlush(any(Payment.class))).thenAnswer(i -> i.getArgument(0));
		when(repo.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));
	}
	
	private ReservationViewDTO reservation(String status) {
		ReservationViewDTO r = new ReservationViewDTO();
		r.setId(1001L);
		r.setStatus(status);
		r.setTotal(new BigDecimal("5.65"));
		r.setCurrency("CAD");
		return r;
	}

	/** Builds a request for reservation 1001, with the given outcome. */
	private PaymentRequest req(String outcome) {
		PaymentRequest r = new PaymentRequest();
		r.setReservationId(1001L);
		r.setSimulatedOutcome(outcome);
		return r;
	}

	@Test
	void successfulPaymentIsRecordedWithAccountFromJwt() {
		Payment p = service.createPayment("C1001", req("SUCCESS"), "t");
		assertEquals(PaymentStatus.SUCCESS, p.getStatus());
		assertEquals("C1001", p.getAccountId());
	}

	@Test
	void outcomeDefaultsToSuccessWhenOmitted() {
		Payment p = service.createPayment("C1001", req(null), "t");
		assertEquals(PaymentStatus.SUCCESS, p.getStatus());
	}

	@Test
	void secondSuccessIsRejected() {
		when(repo.existsByReservationIdAndStatus(1001L, PaymentStatus.SUCCESS)).thenReturn(true);
		assertThrows(ConflictException.class, () -> service.createPayment("C1001", req("SUCCESS"), "t"));
		verify(repo, never()).saveAndFlush(any());
	}
	@Test
	void declinedAttemptAllowedEvenIfAlreadyPaid() {
		when(repo.existsByReservationIdAndStatus(1001L, PaymentStatus.SUCCESS)).thenReturn(true);
		Payment p = service.createPayment("C1001", req("DECLINED"), "t");
		assertEquals(PaymentStatus.DECLINED, p.getStatus());
	}

	@Test
	void missingReservationIs404() {
		when(reservations.get(any(), any())).thenReturn(null);   // overrides the setUp stub
		assertThrows(NotFoundException.class, () -> service.createPayment("C1001", req("SUCCESS"), "t"));
		verify(repo, never()).saveAndFlush(any());
	}
	
	@Test
	void amountAndCurrencyComeFromReservation() {
		Payment p = service.createPayment("C1001", req("SUCCESS"), "t");
		assertEquals(new BigDecimal("5.65"), p.getAmount());
		assertEquals("CAD", p.getCurrency());
	}

	@Test
	void successfulPaymentConfirmsReservation() {
		service.createPayment("C1001", req("SUCCESS"), "t");
		verify(reservations).confirm(1001L);
	}

	@Test
	void declinedPaymentDoesNotConfirmReservation() {
		service.createPayment("C1001", req("DECLINED"), "t");
		verify(reservations, never()).confirm(any());
	}

	@Test
	void successOnNonPendingReservationIsRejected() {
		when(reservations.get(any(), any())).thenReturn(reservation("CANCELLED"));
		assertThrows(ConflictException.class, () -> service.createPayment("C1001", req("SUCCESS"), "t"));
		verify(repo, never()).saveAndFlush(any());
	}

	@Test
	void failedConfirmPropagates() {
		doThrow(new ConflictException("Reservation is no longer awaiting payment"))
				.when(reservations).confirm(1001L);
		assertThrows(ConflictException.class, () -> service.createPayment("C1001", req("SUCCESS"), "t"));
	}

	@Test
	// Only a successful payment can become refunded.
	void refundOnlyWorksForSuccess() {
		Payment declined = new Payment();
		declined.setStatus(PaymentStatus.DECLINED);
		when(repo.findForRefund(1L)).thenReturn(Optional.of(declined));
		assertThrows(ConflictException.class, () -> service.refundPayment(1L));

		Payment ok = new Payment();
		ok.setStatus(PaymentStatus.SUCCESS);
		when(repo.findForRefund(2L)).thenReturn(Optional.of(ok));
		Payment refunded = service.refundPayment(2L);
		assertEquals(PaymentStatus.REFUNDED, refunded.getStatus());
		assertNotNull(refunded.getRefundedAt());
	}
}
