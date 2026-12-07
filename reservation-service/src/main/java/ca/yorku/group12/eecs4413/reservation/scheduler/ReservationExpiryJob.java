package ca.yorku.group12.eecs4413.reservation.scheduler;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ca.yorku.group12.eecs4413.reservation.service.ReservationService;

@Component
public class ReservationExpiryJob {
	
	private static final Logger log = LoggerFactory.getLogger(ReservationExpiryJob.class);
	
	private final ReservationService reserveService;
	private final Duration expiry = Duration.ofMinutes(2);

	public ReservationExpiryJob(ReservationService reserveService) {
		this.reserveService = reserveService;
	}
	
    @Scheduled(fixedDelay = 30_000)
    public void expireStale() {
        int n = reserveService.expireUnpaid(Instant.now().minus(expiry));
        
        if (n > 0) log.info("Cancelled {} unpaid reservations pending for {} or more", n, expiry);
    }
}
