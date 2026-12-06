package ca.yorku.group12.eecs4413.payment.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.yorku.group12.eecs4413.payment.dto.PaymentRequest;
import ca.yorku.group12.eecs4413.payment.entity.Payment;
import ca.yorku.group12.eecs4413.payment.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

	private final PaymentService service;

	public PaymentController(PaymentService service) {
		this.service = service;
	}

	@PostMapping
	public ResponseEntity<Payment> create(@Valid @RequestBody PaymentRequest request,
										  Authentication auth, HttpServletRequest http) {
		String token = http.getHeader("Authorization").substring(7);
		Payment payment = service.createPayment(auth.getName(), request, token);
		return ResponseEntity.status(HttpStatus.CREATED).body(payment);
	}

	@GetMapping
	@PreAuthorize("hasRole('ADMIN')")
	public List<Payment> list() {
		return service.getAllPayments();
	}

	@GetMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public Payment get(@PathVariable Long id) {
		return service.getPayment(id);
	}

	@PostMapping("/{id}/refund")
	@PreAuthorize("hasRole('ADMIN')")
	public Payment refund(@PathVariable Long id) {
		return service.refundPayment(id);
	}
}
