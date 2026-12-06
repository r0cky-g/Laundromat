package ca.yorku.group12.eecs4413.notification.controller;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import ca.yorku.group12.eecs4413.notification.dto.NotificationDetail;
import ca.yorku.group12.eecs4413.notification.dto.NotificationSummary;
import ca.yorku.group12.eecs4413.notification.service.NotificationService;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;
    private final JwtParser tokens;

    public NotificationController(NotificationService notifications, @Value("${jwt.secret}") String secret) {
        this.notifications = notifications;
        SecretKey key = secret.isBlank() ? null : Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.tokens = key == null ? null : Jwts.parser().verifyWith(key).build();
    }

    // Show only the signed-in account's notifications.
    @GetMapping
    public List<NotificationSummary> getHistory(
            @RequestHeader(value = "Authorization", required = false) String authorization) throws SQLException {
        return notifications.getHistory(getAccountId(authorization));
    }

    @GetMapping("/{notificationId}")
    public ResponseEntity<NotificationDetail> getDetail(@PathVariable long notificationId,
            @RequestHeader(value = "Authorization", required = false) String authorization) throws SQLException {
        return ResponseEntity.of(notifications.getDetail(notificationId, getAccountId(authorization)));
    }

    // Read the account ID from a valid, unexpired token.
    private String getAccountId(String authorization) {
        if (tokens != null && authorization != null && authorization.startsWith("Bearer ")) {
            try {
                var claims = tokens.parseSignedClaims(authorization.substring(7)).getPayload();
                String accountId = claims.getSubject();
                if (accountId != null && !accountId.isBlank() && claims.getExpiration() != null) {
                    return accountId;
                }
            } catch (JwtException | IllegalArgumentException ignored) {
                // The customer needs to log in again.
            }
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
}
