package ca.yorku.group12.eecs4413.reservation.controller;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ca.yorku.group12.eecs4413.reservation.dto.MachineReservationDTO;
import ca.yorku.group12.eecs4413.reservation.dto.request.CreateReservationRequest;
import ca.yorku.group12.eecs4413.reservation.dto.response.ReservationResponse;
import ca.yorku.group12.eecs4413.reservation.service.ReservationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
	
	private final ReservationService reserveService;
	
	public ReservationController(ReservationService reserveService) {
		this.reserveService = reserveService;
	}

	@GetMapping("/machine/{machineId}/schedule")
	public ResponseEntity<List<MachineReservationDTO>> getMachineSchedule(@PathVariable @Min(1) int machineId) {
		return ResponseEntity.ok(reserveService.getMachineSchedule(machineId));
	}
	
	@PostMapping("/reserve")
    public ResponseEntity<ReservationResponse> reserve(@Valid @RequestBody CreateReservationRequest req, @AuthenticationPrincipal Jwt jwt) {
		ReservationResponse created = reserveService.createReservation(jwt.getSubject(), req);
        
		return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
	
}
