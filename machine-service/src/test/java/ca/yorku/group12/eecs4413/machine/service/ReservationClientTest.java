package ca.yorku.group12.eecs4413.machine.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import ca.yorku.group12.eecs4413.machine.dto.ReservationWindow;

class ReservationClientTest {

	private static final Instant START = Instant.parse("2026-12-05T15:00:00Z");
	private static final Instant END = Instant.parse("2026-12-05T16:00:00Z");

	@Test
	void overlapUsesAHalfOpenWindow() {
		ReservationWindow window = new ReservationWindow();
		window.setStartTime(START);
		window.setEndTime(END);

		assertTrue(ReservationClient.overlaps(
				Instant.parse("2026-12-05T15:30:00Z"),
				Instant.parse("2026-12-05T16:30:00Z"),
				window));
		assertFalse(ReservationClient.overlaps(END, END.plusSeconds(3600), window));
		assertTrue(ReservationClient.covers(START, window));
		assertFalse(ReservationClient.covers(END, window));
	}

	@Test
	void scheduleConflictComesFromReservationService() {
		RestClient.Builder builder = RestClient.builder().baseUrl("http://reservation");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo("http://reservation/api/reservations/machine/4/schedule"))
				.andRespond(withSuccess(
						"[{\"startTime\":\"2026-12-05T15:00:00Z\",\"endTime\":\"2026-12-05T16:00:00Z\"}]",
						MediaType.APPLICATION_JSON));

		ReservationClient client = new ReservationClient(builder.build());

		assertFalse(client.checkReservation(4, START.plusSeconds(60), END.plusSeconds(60)));
		server.verify();
	}

	@Test
	void unreachableReservationServiceIsNotTreatedAsFree() {
		RestClient.Builder builder = RestClient.builder().baseUrl("http://reservation");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo("http://reservation/api/reservations/machine/4/schedule"))
				.andRespond(withServerError());

		ReservationClient client = new ReservationClient(builder.build());

		assertFalse(client.checkReservation(4, START, END));
	}
}
