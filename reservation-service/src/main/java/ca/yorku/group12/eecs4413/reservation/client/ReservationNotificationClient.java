package ca.yorku.group12.eecs4413.reservation.client;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ca.yorku.group12.eecs4413.reservation.service.ReservationService.ReservationCancelled;
import ca.yorku.group12.eecs4413.reservation.service.ReservationService.ReservationConfirmed;

@Component
// Send reservation emails after saving the booking change.
public class ReservationNotificationClient {
    private static final Logger LOG = LoggerFactory.getLogger(ReservationNotificationClient.class);
    private final RestClient notifications;
    private final String internalKey;

    public ReservationNotificationClient(@Value("${notification-service.base-url}") String baseUrl,
            @Value("${internal.reserve.api-key}") String internalKey) {
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(2));
        requests.setReadTimeout(Duration.ofSeconds(15));
        this.notifications = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
        this.internalKey = internalKey;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void sendConfirmation(ReservationConfirmed event) {
        sendNotification("reservation-confirmed", event.reservationId(), event);
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void sendCancellation(ReservationCancelled event) {
        sendNotification("reservation-cancelled", event.reservationId(), event);
    }

    // Log mail failures without changing the reservation result.
    private void sendNotification(String path, long reservationId, Object event) {
        try {
            notifications.post().uri("/internal/notifications/{path}", path)
                    .header("X-Internal-Key", internalKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(event)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException error) {
            LOG.warn("Could not send {} for reservation {}: {}",
                    path, reservationId, error.getClass().getSimpleName());
        }
    }
}
