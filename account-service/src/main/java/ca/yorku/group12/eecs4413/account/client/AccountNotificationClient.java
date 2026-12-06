package ca.yorku.group12.eecs4413.account.client;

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

import ca.yorku.group12.eecs4413.account.service.AuthService.CustomerRegistered;

@Component
public class AccountNotificationClient {
    private static final Logger LOG = LoggerFactory.getLogger(AccountNotificationClient.class);
    private final RestClient client;
    private final String internalKey;

    public AccountNotificationClient(@Value("${notification-service.base-url}") String baseUrl,
            @Value("${notification.internal.account-key}") String internalKey) {
        var requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(8));
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
        this.internalKey = internalKey;
    }

    // Wait for a surrounding transaction to commit. Otherwise, signup has already saved the account.
    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void sendRegistrationEmail(CustomerRegistered event) {
        try {
            send("account-registered", event);
        } catch (RestClientException error) {
            LOG.warn("Could not send account registration email for account {}: {}",
                    event.accountId(), error.getClass().getSimpleName());
        }
    }

    // Ask Notification Service to send the code to the registered email.
    public void sendCode(Long accountId, String email, String code) {
        send("password-reset", new PasswordResetNotice(accountId.toString(), email, code));
    }

    private void send(String path, Object notice) {
        if (internalKey.isBlank()) {
            throw new RestClientException("Account notification key is missing.");
        }
        client.post()
                .uri("/internal/notifications/{path}", path)
                .header("X-Internal-Key", internalKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(notice)
                .retrieve()
                .toBodilessEntity();
    }

    private record PasswordResetNotice(String accountId, String email, String verificationCode) {}
}
