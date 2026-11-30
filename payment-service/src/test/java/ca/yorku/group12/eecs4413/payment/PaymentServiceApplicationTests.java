package ca.yorku.group12.eecs4413.payment;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Disabled("Needs a running PostgreSQL (payment_db) and PAYMENT_DB_PASSWORD. Remove @Disabled to run it manually.")
class PaymentServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
