package ca.yorku.group12.eecs4413.machine.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ca.yorku.group12.eecs4413.machine.dto.CycleCompletionNotice;

@Component
public class NotificationClient {

	private static final Logger log = LoggerFactory.getLogger(NotificationClient.class);

	private final RestClient http;
	private final String internalKey;

	public NotificationClient(
			@Value("${notification-service.base-url}") String baseUrl,
			@Value("${internal.reserve.api-key}") String internalKey) {
		this.http = ServiceHttp.create(baseUrl);
		this.internalKey = internalKey;
	}

	public void sendCycleCompleted(String accountId, String email, int machineId) {
		try {
			http.post()
					.uri("/internal/notifications/cycle-completed")
					.header("X-Internal-Key", internalKey)
					.contentType(MediaType.APPLICATION_JSON)
					.body(new CycleCompletionNotice(accountId, email, machineId))
					.retrieve()
					.toBodilessEntity();
		} catch (RestClientException e) {
			log.warn("Cycle completion notice for machine {} was not sent: {}", machineId, e.getMessage());
		}
	}
}
