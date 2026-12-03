package ca.yorku.group12.eecs4413.payment.client;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ca.yorku.group12.eecs4413.payment.dto.ReservationViewDTO;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.ConflictException;
import ca.yorku.group12.eecs4413.payment.exception.Exceptions.ServiceUnavailableException;

/**
 * Asks the Reservation Service whether a reservation exists (FR-33).
 * Switched off by default (reservation.validation.enabled=false) until the Reservation Service
 * has a GET /api/reservations/{id} endpoint.
 */
@Component
public class ReservationClient {

	private final boolean enabled;
	private final RestClient http;
	private final String internalReserveKey;

	public ReservationClient(@Value("${reservation.validation.enabled}") boolean enabled,
							 @Value("${reservation.service.url}") String baseUrl, @Value("${internal.reserve.api-key}") String internalReserveKey) {
		this.enabled = enabled;
		this.http = RestClient.builder().baseUrl(baseUrl).build();
		this.internalReserveKey = internalReserveKey;
	}
	
	// Returns the reservation, or null if it doesn't exist (or isn't the caller's). */
	public ReservationViewDTO get(Long reservationId, String bearerToken) {
	    if (!enabled) {
	        return stub(reservationId);
	    }
	    try {
	        return http.get()
	                .uri("/api/reservations/{id}", reservationId)
	                .header("Authorization", "Bearer " + bearerToken)
	                .exchange((request, response) -> {
	                    if (response.getStatusCode().value() == 404) {
	                        return null;
	                    }
	                    if (!response.getStatusCode().is2xxSuccessful()) {
	                        throw new ServiceUnavailableException(
	                                "Reservation service returned " + response.getStatusCode(), null);
	                    }
	                    return response.bodyTo(ReservationViewDTO.class);
	                });
	    } catch (RestClientException e) {
	        throw new ServiceUnavailableException("Reservation service is unavailable", e);
	    }
	}
	
	public void confirm(Long reservationId) {
	    if (!enabled) {
	        return;
	    }
	    try {
	        http.post()
	                .uri("/internal/reservations/{id}/confirm", reservationId)
	                .header("X-Internal-Key", internalReserveKey)
	                .exchange((request, response) -> {
	                    int code = response.getStatusCode().value();
	                    if (code == 409) {
	                        throw new ConflictException("Reservation is no longer awaiting payment");
	                    }
	                    if (!response.getStatusCode().is2xxSuccessful()) {
	                        throw new ServiceUnavailableException(
	                                "Reservation service returned " + response.getStatusCode(), null);
	                    }
	                    return null;
	                });
	    } catch (RestClientException e) {
	        throw new ServiceUnavailableException("Reservation service is unavailable", e);
	    }
	}
	
	private ReservationViewDTO stub(Long reservationId) {
	    ReservationViewDTO r = new ReservationViewDTO();
	    r.setId(reservationId);
	    r.setStatus("PENDING_PAYMENT");
	    r.setTotal(new BigDecimal("5.65"));    // arbitrary placeholder
	    r.setCurrency("CAD");
	    return r;
	}
}
