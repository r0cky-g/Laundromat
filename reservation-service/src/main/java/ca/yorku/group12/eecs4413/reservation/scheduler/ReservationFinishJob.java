package ca.yorku.group12.eecs4413.reservation.scheduler;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import ca.yorku.group12.eecs4413.reservation.repository.ReservationRepository;

@Component
public class ReservationFinishJob {

	private static final Logger log = LoggerFactory.getLogger(ReservationFinishJob.class);
	private final ReservationRepository reserveRepo;

	public ReservationFinishJob(ReservationRepository reserveRepo) {
		this.reserveRepo = reserveRepo;
	}

	@Scheduled(fixedDelay = 60_000)
	public void finishPast() {
		int n = reserveRepo.finishPast(Instant.now());
		
		if (n > 0) log.info("Marked {} reservations finished", n);
	}
	
}
