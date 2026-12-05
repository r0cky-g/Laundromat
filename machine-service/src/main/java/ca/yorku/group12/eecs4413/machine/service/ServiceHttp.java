package ca.yorku.group12.eecs4413.machine.service;

import java.time.Duration;

import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

final class ServiceHttp {

	private ServiceHttp() {
	}

	static RestClient create(String baseUrl) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(Duration.ofMillis(500));
		requestFactory.setReadTimeout(Duration.ofSeconds(1));
		return RestClient.builder()
				.baseUrl(baseUrl)
				.requestFactory(requestFactory)
				.build();
	}
}
