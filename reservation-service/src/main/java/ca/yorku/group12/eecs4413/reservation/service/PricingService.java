package ca.yorku.group12.eecs4413.reservation.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Service;

import ca.yorku.group12.eecs4413.reservation.model.Price;

@Service
public class PricingService {
	
    private static final BigDecimal HOURLY_RATE = new BigDecimal(5.00);
    private static final int TAX_RATE = 13;                 // whole percent
    private static final String CURRENCY = "CAD";
    private static final BigDecimal MINUTES_PER_HOUR = BigDecimal.valueOf(60);
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    // Charge for the reserved minutes and round the tax separately.
    public Price quote(Instant start, Instant end) {
        long minutes = Duration.between(start, end).toMinutes();

        BigDecimal subtotal = HOURLY_RATE
                .multiply(BigDecimal.valueOf(minutes))
                .divide(MINUTES_PER_HOUR, 2, RoundingMode.HALF_UP);

        BigDecimal taxAmount = subtotal
                .multiply(BigDecimal.valueOf(TAX_RATE))
                .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);

        BigDecimal total = subtotal.add(taxAmount);

        return new Price(subtotal, TAX_RATE, taxAmount, total, CURRENCY);
    }
}
