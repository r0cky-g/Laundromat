package ca.yorku.group12.eecs4413.notification.model;

import java.time.LocalDateTime;

// Store the delivery status and the times the notification was created and sent.
public record Notification(
        Long notificationId,
        String accountId,
        String email,
        String type,
        String subject,
        String message,
        String status,
        LocalDateTime createdAt,
        LocalDateTime sentAt
) {
}
