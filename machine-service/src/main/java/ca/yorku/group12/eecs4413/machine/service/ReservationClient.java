package ca.yorku.group12.eecs4413.machine.service;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ca.yorku.group12.eecs4413.machine.dto.ActiveReservation;
import ca.yorku.group12.eecs4413.machine.dto.ReservationWindow;

@Component
public class ReservationClient {

	private static final Logger log = LoggerFactory.getLogger(ReservationClient.class);
	private static final ParameterizedTypeReference<List<ReservationWindow>> SCHEDULE =
			new ParameterizedTypeReference<>() {
			};

	private final RestClient http;
	private final String internalKey;

	@Autowired
	public ReservationClient(
			@Value("${reservation-service.base-url}") String baseUrl,
			@Value("${internal.reserve.api-key}") String internalKey) {
		this(ServiceHttp.create(baseUrl), internalKey);
	}

	ReservationClient(RestClient http) {
		this(http, null);
	}

	private ReservationClient(RestClient http, String internalKey) {
		this.http = http;
		this.internalKey = internalKey;
	}

	public boolean checkReservation(int machineId, Instant startTime, Instant endTime) {
		Optional<List<ReservationWindow>> schedule = findSchedule(machineId);
		if (schedule.isEmpty()) {
			return false;
		}
		return schedule.get().stream()
				.noneMatch(window -> overlaps(startTime, endTime, window));
	}

	public Optional<Boolean> reservedNow(int machineId) {
		return findSchedule(machineId).map(windows -> windows.stream()
				.anyMatch(window -> covers(Instant.now(), window)));
	}

	public Optional<String> findActiveAccountId(int machineId) {
		try {
			return http.get()
					.uri("/internal/reservations/machine/{machineId}/active", machineId)
					.header("X-Internal-Key", internalKey == null ? "" : internalKey)
					.exchange((request, response) -> {
						int code = response.getStatusCode().value();
						if (code == 404) {
							return Optional.empty();
						}
						if (!response.getStatusCode().is2xxSuccessful()) {
							log.warn("Active reservation for machine {} returned {}", machineId, code);
							return Optional.empty();
						}
						ActiveReservation active = response.bodyTo(ActiveReservation.class);
						if (active == null || active.getAccountId() == null || active.getAccountId().isBlank()) {
							return Optional.empty();
						}
						return Optional.of(active.getAccountId());
					});
		} catch (RestClientException e) {
			log.warn("Active reservation for machine {} is unavailable: {}", machineId, e.getMessage());
			return Optional.empty();
		}
	}

	public void notifyReservationUpdate(int machineId, String status) {
		log.debug("Machine {} is {} locally; reservation status is read from its public schedule", machineId, status);
	}


	Optional<List<ReservationWindow>> findSchedule(int machineId) {
		try {
			List<ReservationWindow> windows = http.get()
					.uri("/api/reservations/machine/{machineId}/schedule", machineId)
					.retrieve()
					.body(SCHEDULE);
	
			if (windows == null) {
				return Optional.empty();
			}
	
			// Reject malformed reservation data instead of
			// accidentally treating it as an available machine.
			boolean invalidWindow = windows.stream().anyMatch(window ->
					window == null
					|| window.getStartTime() == null
					|| window.getEndTime() == null
					|| !window.getEndTime().isAfter(window.getStartTime()));
	
			if (invalidWindow) {
				log.warn("Invalid reservation schedule for machine {}", machineId);
				return Optional.empty();
			}
	
			return Optional.of(windows);
	
		} catch (RestClientException e) {
			log.warn("Reservation schedule for machine {} is unavailable: {}",
					machineId, e.getMessage());
			return Optional.empty();
		}
	}
	

	static boolean overlaps(Instant start, Instant end, ReservationWindow window) {
		if (window == null || window.getStartTime() == null || window.getEndTime() == null) {
			return false;
		}
		return start.isBefore(window.getEndTime()) && end.isAfter(window.getStartTime());
	}

	static boolean covers(Instant instant, ReservationWindow window) {
		if (window == null || window.getStartTime() == null || window.getEndTime() == null) {
			return false;
		}
		return !instant.isBefore(window.getStartTime()) && instant.isBefore(window.getEndTime());
	}

}
