package ca.yorku.group12.eecs4413.machine.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import ca.yorku.group12.eecs4413.machine.service.MachineService.CycleCompleted;

@Component
public class CycleCompletionNotifier {
    private static final Logger LOG = LoggerFactory.getLogger(CycleCompletionNotifier.class);
    private final AccountClient accounts;
    private final NotificationClient notifications;

    public CycleCompletionNotifier(AccountClient accounts, NotificationClient notifications) {
        this.accounts = accounts;
        this.notifications = notifications;
    }

    // Send the completion notice after the machine status has been saved.
    @Async
    @TransactionalEventListener(fallbackExecution = true)
    public void notifyCompleted(CycleCompleted event) {
        try {
            accounts.findEmail(event.accountId()).ifPresent(email ->
                    notifications.sendCycleCompleted(event.accountId(), email, event.machineId()));
        } catch (RuntimeException error) {
            LOG.warn("Could not send completion notice for machine {}: {}",
                    event.machineId(), error.getClass().getSimpleName());
        }
    }
}
