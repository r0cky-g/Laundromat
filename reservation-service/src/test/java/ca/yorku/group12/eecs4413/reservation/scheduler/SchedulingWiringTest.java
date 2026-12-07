package ca.yorku.group12.eecs4413.reservation.scheduler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;

@SpringJUnitConfig(SchedulingWiringTest.TestConfig.class)
class SchedulingWiringTest {

	@Configuration
	@EnableScheduling
	@ComponentScan(basePackageClasses = ReservationFinishJob.class)
	static class TestConfig {
		@Bean
		ReservationRepository reservationRepository() {
			return Mockito.mock(ReservationRepository.class);
		}
	}
	
	@MockitoBean ReservationRepository repo;

	@Test
	void jobsRunOnTheirOwn() {
		await().atMost(Duration.ofSeconds(3))
		       .untilAsserted(() -> {
			       verify(repo, atLeastOnce()).finishPast(any());
			       verify(repo, atLeastOnce()).expireStalePending(any());
		       });
	}
}
