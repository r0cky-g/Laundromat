package ca.yorku.group12.eecs4413.machine.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class CycleCompletionNotifier {

	private static final Logger log = LoggerFactory.getLogger(CycleCompletionNotifier.class);

	private final ReservationClient reservationClient;
	private final AccountClient accountClient;
	private final NotificationClient notificationClient;

	public CycleCompletionNotifier(
			ReservationClient reservationClient,
			AccountClient accountClient,
			NotificationClient notificationClient) {
		this.reservationClient = reservationClient;
		this.accountClient = accountClient;
		this.notificationClient = notificationClient;
	}

	public void notifyCompleted(int machineId) {
		try {
			reservationClient.findActiveAccountId(machineId).ifPresent(accountId ->
					accountClient.findEmail(accountId).ifPresent(email ->
							notificationClient.sendCycleCompleted(accountId, email, machineId)));
		} catch (RuntimeException e) {
			log.warn("Cycle completion notice for machine {} was not sent: {}", machineId, e.getMessage());
		}
	}
}
