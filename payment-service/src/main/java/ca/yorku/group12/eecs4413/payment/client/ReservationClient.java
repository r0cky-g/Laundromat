package ca.yorku.group12.eecs4413.payment.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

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

	public ReservationClient(@Value("${reservation.validation.enabled}") boolean enabled,
							 @Value("${reservation.service.url}") String baseUrl) {
		this.enabled = enabled;
		this.http = RestClient.builder().baseUrl(baseUrl).build();
	}

	public boolean exists(Long reservationId, String bearerToken) {
		if (!enabled) {
			return true;
		}
		try {
			HttpStatusCode status = http.get()
					.uri("/api/reservations/{id}", reservationId)
					.header("Authorization", "Bearer " + bearerToken)
					.exchange((request, response) -> response.getStatusCode());
			return status.is2xxSuccessful();
		} catch (RestClientException e) {
			throw new ServiceUnavailableException("Reservation service is unavailable", e);
		}
	}
}
