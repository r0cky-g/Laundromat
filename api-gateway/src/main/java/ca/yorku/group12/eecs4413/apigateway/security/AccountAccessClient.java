package ca.yorku.group12.eecs4413.apigateway.security;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class AccountAccessClient {
    private final RestClient account;

    AccountAccessClient(@Value("${ACCOUNT_SERVICE_URL:http://localhost:8082}") String baseUrl) {
        var requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(Duration.ofSeconds(1));
        requests.setReadTimeout(Duration.ofSeconds(2));
        account = RestClient.builder().baseUrl(baseUrl).requestFactory(requests).build();
    }

    // Ask Account Service whether this token still belongs to an active account.
    boolean isActive(String authorization) {
        try {
            return account.get().uri("/internal/accounts/access").header("Authorization", authorization)
                    .retrieve().toBodilessEntity().getStatusCode().value() == 204;
        } catch (RestClientException error) {
            return false;
        }
    }
}
