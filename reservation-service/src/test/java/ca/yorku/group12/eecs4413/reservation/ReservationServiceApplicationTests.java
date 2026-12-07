package ca.yorku.group12.eecs4413.reservation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import ca.yorku.group12.eecs4413.reservation.entity.ReservationStatus;
import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;

@SpringBootTest
class ReservationServiceApplicationTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private ReservationRepository reservations;

	@Test
	void contextLoads() {
	}

	@Test
	@Transactional
	void expiryCannotCancelAReservationConfirmedAfterLookup() {
		long id = jdbc.queryForObject("""
				INSERT INTO reservations (account_id, machine_id, machine_type, start_time,
				    end_time, subtotal, tax_rate, tax_amount, total, currency, status, created_at)
				VALUES ('expiry-test', 90001, 'WASHER', NOW() + INTERVAL '1 hour',
				    NOW() + INTERVAL '2 hours', 5.00, 0, 0, 5.00, 'CAD',
				    'PENDING_PAYMENT', NOW() - INTERVAL '3 minutes')
				RETURNING id
				""", Long.class);
		assertEquals(ReservationStatus.PENDING_PAYMENT, reservations.findById(id).orElseThrow().getStatus());

		assertEquals(1, reservations.confirmIfPending(id));

		assertEquals(0, reservations.cancelIfPending(id));
		assertEquals(ReservationStatus.CONFIRMED, reservations.findById(id).orElseThrow().getStatus());
	}

}
