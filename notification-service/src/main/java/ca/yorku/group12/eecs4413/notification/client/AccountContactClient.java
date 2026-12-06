package ca.yorku.group12.eecs4413.notification.client;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AccountContactClient {
    private final RestClient accounts;
    private final String internalKey;

    public AccountContactClient(@Value("${account-service.base-url}") String baseUrl,
            @Value("${internal.reserve.api-key}") String internalKey) {
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(2));
        requests.setReadTimeout(Duration.ofSeconds(3));
        this.accounts = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
        this.internalKey = internalKey;
    }

    // Get the registered email from Account Service using the account ID.
    public String findEmail(String accountId) {
        var contact = accounts.get().uri("/internal/accounts/{accountId}", accountId)
                .header("X-Internal-Key", internalKey)
                .retrieve()
                .body(AccountContact.class);
        return contact == null ? null : contact.email();
    }

    private record AccountContact(String email) {}
}
