package ca.yorku.group12.eecs4413.reservation.service;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import ca.yorku.group12.eecs4413.reservation.model.Price;
import ca.yorku.group12.eecs4413.reservation.service.PricingService;

class PricingServiceTest {

	PricingService pricing = new PricingService();
	Instant start = Instant.parse("2026-12-05T15:00:00Z");

	@Test
	void thirtyMinutesCostsTwoFifty() {
		Price p = pricing.quote(start, start.plus(Duration.ofMinutes(30)));
		assertEquals(new BigDecimal("2.50"), p.getSubtotal());
		assertEquals(new BigDecimal("0.33"), p.getTaxAmount());
		assertEquals(new BigDecimal("2.83"), p.getTotal());
	}

	@Test
	void ninetyMinutesRoundsTaxHalfUp() {
		Price p = pricing.quote(start, start.plus(Duration.ofMinutes(90)));
		assertEquals(new BigDecimal("7.50"), p.getSubtotal());
		assertEquals(new BigDecimal("0.98"), p.getTaxAmount());
		assertEquals(new BigDecimal("8.48"), p.getTotal());
	}
}
