package ca.yorku.group12.eecs4413.machine.service;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import ca.yorku.group12.eecs4413.machine.dto.AccountContact;

@Component
public class AccountClient {

	private static final Logger log = LoggerFactory.getLogger(AccountClient.class);

	private final RestClient http;
	private final String internalKey;

	public AccountClient(
			@Value("${account-service.base-url}") String baseUrl,
			@Value("${internal.reserve.api-key}") String internalKey) {
		this.http = ServiceHttp.create(baseUrl);
		this.internalKey = internalKey;
	}

	public Optional<String> findEmail(String accountId) {
		try {
			return http.get()
					.uri("/internal/accounts/{accountId}", accountId)
					.header("X-Internal-Key", internalKey)
					.exchange((request, response) -> {
						int code = response.getStatusCode().value();
						if (code == 404) {
							return Optional.empty();
						}
						if (!response.getStatusCode().is2xxSuccessful()) {
							log.warn("Account {} returned {}", accountId, code);
							return Optional.empty();
						}
						AccountContact contact = response.bodyTo(AccountContact.class);
						if (contact == null || contact.getEmail() == null || contact.getEmail().isBlank()) {
							return Optional.empty();
						}
						return Optional.of(contact.getEmail());
					});
		} catch (RestClientException e) {
			log.warn("Account {} is unavailable: {}", accountId, e.getMessage());
			return Optional.empty();
		}
	}
}
