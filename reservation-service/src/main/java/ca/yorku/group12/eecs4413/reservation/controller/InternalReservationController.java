package ca.yorku.group12.eecs4413.reservation.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import ca.yorku.group12.eecs4413.reservation.service.ReservationService;

@RestController
@RequestMapping("/internal/reservations")
public class InternalReservationController {
	
	private final ReservationService reserveService;
    private final String internalReserveKey;

    public InternalReservationController(ReservationService reserveService, @Value("${internal.reserve.api-key}") String internalReserveKey) {
        this.reserveService = reserveService;
        this.internalReserveKey = internalReserveKey;
    }

    @PatchMapping("/{id}/confirm")
    public ResponseEntity<Void> confirm(@PathVariable long id,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!hasInternalKey(key)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        
        reserveService.confirmAfterPayment(id);
        
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/machine/{machineId}/active")
    // Return the customer whose confirmed reservation is using this machine now.
    public ResponseEntity<ActiveReservation> findActiveReservation(@PathVariable int machineId,
            @RequestHeader(value = "X-Internal-Key", required = false) String key) {
        if (!hasInternalKey(key)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.of(reserveService.findActiveAccountId(machineId).map(ActiveReservation::new));
    }

    private boolean hasInternalKey(String key) {
        return key != null && !internalReserveKey.isBlank() && MessageDigest.isEqual(
                key.getBytes(StandardCharsets.UTF_8), internalReserveKey.getBytes(StandardCharsets.UTF_8));
    }

    public record ActiveReservation(String accountId) {}
}
