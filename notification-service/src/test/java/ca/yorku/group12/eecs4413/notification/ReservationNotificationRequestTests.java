package ca.yorku.group12.eecs4413.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import ca.yorku.group12.eecs4413.notification.dto.ReservationNotificationRequest;
import tools.jackson.databind.json.JsonMapper;

class ReservationNotificationRequestTests {

    @Test
    // Use the same field names as the reservation event.
    void readsReservationFieldsAndUtcTimesFromJson() {
        String json = """
                {
                  "reservationId": 42,
                  "accountId": "C1001",
                  "machineId": 3,
                  "startTime": "2026-12-05T19:00:00Z",
                  "endTime": "2026-12-05T20:00:00Z"
                }
                """;

        var request = JsonMapper.builder().build().readValue(json, ReservationNotificationRequest.class);

        assertEquals(42L, request.reservationId());
        assertEquals("C1001", request.accountId());
        assertEquals(3, request.machineId());
        assertEquals(Instant.parse("2026-12-05T19:00:00Z"), request.startTime());
        assertEquals(Instant.parse("2026-12-05T20:00:00Z"), request.endTime());
    }
}
