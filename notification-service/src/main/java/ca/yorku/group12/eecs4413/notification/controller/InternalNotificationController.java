package ca.yorku.group12.eecs4413.notification.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.notification.client.AccountContactClient;
import ca.yorku.group12.eecs4413.notification.dto.ReservationNotificationRequest;
import ca.yorku.group12.eecs4413.notification.service.NotificationService;

@RestController
@RequestMapping("/internal/notifications")
public class InternalNotificationController {

    private static final ZoneId LAUNDRY_ZONE = ZoneId.of("America/Toronto");

    private final NotificationService notificationService;
    private final AccountContactClient accounts;
    private final String machineInternalKey;
    private final String accountInternalKey;

    public InternalNotificationController(NotificationService notificationService, AccountContactClient accounts,
            @Value("${internal.reserve.api-key}") String machineInternalKey,
            @Value("${notification.internal.account-key}") String accountInternalKey) {
        this.notificationService = notificationService;
        this.accounts = accounts;
        this.machineInternalKey = machineInternalKey;
        this.accountInternalKey = accountInternalKey;
    }

    // Send the confirmation after Reservation Service confirms the booking.
    @PostMapping("/reservation-confirmed")
    public ResponseEntity<Void> reservationConfirmed(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestBody ReservationNotificationRequest request) throws SQLException {
        String email = getReservationEmail(key, request);
        notificationService.sendReservationConfirmation(request.accountId(), email, request.machineId(),
                request.startTime().atZone(LAUNDRY_ZONE).toOffsetDateTime(),
                request.endTime().atZone(LAUNDRY_ZONE).toOffsetDateTime());
        return ResponseEntity.noContent().build();
    }

    // Send a separate email when the customer cancels.
    @PostMapping("/reservation-cancelled")
    public ResponseEntity<Void> reservationCancelled(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestBody ReservationNotificationRequest request) throws SQLException {
        String email = getReservationEmail(key, request);
        notificationService.sendReservationCancellation(request.accountId(), email, request.machineId(),
                request.startTime().atZone(LAUNDRY_ZONE).toOffsetDateTime(),
                request.endTime().atZone(LAUNDRY_ZONE).toOffsetDateTime());
        return ResponseEntity.noContent().build();
    }

    // Check the service key and look up the email registered to this account.
    private String getReservationEmail(String key, ReservationNotificationRequest request) {
        requireInternalKey(key, machineInternalKey);
        if (request.reservationId() <= 0 || request.machineId() <= 0 || request.accountId() == null
                || request.accountId().isBlank() || request.accountId().length() > 255
                || request.startTime() == null || request.endTime() == null
                || !request.startTime().isBefore(request.endTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid reservation notification.");
        }

        String email;
        try {
            email = accounts.findEmail(request.accountId());
        } catch (RestClientException error) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not look up the registered email.");
        }
        if (!isValidRecipient(request.accountId(), email)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "No registered email was found.");
        }

        return email;
    }

    // Machine Service sends the customer and machine details after the cycle ends.
    @PostMapping("/cycle-completed")
    public ResponseEntity<Void> cycleCompleted(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestBody CycleCompletionNotice notice) throws SQLException {
        requireInternalKey(key, machineInternalKey);

        if (!isValidRecipient(notice.accountId(), notice.email()) || notice.machineId() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid cycle completion notice.");
        }

        notificationService.sendCycleCompletion(notice.accountId(), notice.email(), notice.machineId());
        return ResponseEntity.noContent().build();
    }

    // Account Service supplies the saved Account ID and registered email.
    @PostMapping("/account-registered")
    public ResponseEntity<Void> accountRegistered(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestBody RegistrationNotice notice) throws SQLException {
        requireInternalKey(key, accountInternalKey);

        String accountId = Long.toString(notice.accountId());
        if (notice.accountId() <= 0 || !isValidRecipient(accountId, notice.email())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid account registration notice.");
        }

        notificationService.sendRegistrationEmail(accountId, notice.email());
        return ResponseEntity.noContent().build();
    }

    // Use the Account Service key for password reset emails.
    @PostMapping("/password-reset")
    public ResponseEntity<SendNotificationResponse> sendPasswordReset(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestBody PasswordResetEmailRequest request) throws SQLException {
        requireInternalKey(key, accountInternalKey);

        if (!isValidRecipient(request.accountId(), request.email())
                || request.verificationCode() == null || !request.verificationCode().matches("[0-9]{6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password reset email request.");
        }

        long notificationId = notificationService.sendPasswordResetCode(
                request.accountId(), request.email(), request.verificationCode());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new SendNotificationResponse(notificationId, "SENT"));
    }

    private void requireInternalKey(String suppliedKey, String expectedKey) {
        if (suppliedKey == null || expectedKey.isBlank() || !MessageDigest.isEqual(
                suppliedKey.getBytes(StandardCharsets.UTF_8), expectedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    private boolean isValidRecipient(String accountId, String email) {
        return accountId != null && !accountId.isBlank() && accountId.length() <= 255
                && email != null && email.length() <= 254 && email.matches("[^\\s@,;<>]+@[^\\s@,;<>]+");
    }

    public record CycleCompletionNotice(String accountId, String email, int machineId) {}

    public record RegistrationNotice(long accountId, String email) {}

    public record PasswordResetEmailRequest(String accountId, String email, String verificationCode) {}

    public record SendNotificationResponse(long notificationId, String status) {}
}
