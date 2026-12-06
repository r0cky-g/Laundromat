package ca.yorku.group12.eecs4413.notification.dto;

import java.time.Instant;

// Booking details from Reservation Service, with times stored as instants.
public record ReservationNotificationRequest(
        long reservationId,
        String accountId,
        int machineId,
        Instant startTime,
        Instant endTime
) {
}
