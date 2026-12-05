package ca.yorku.group12.eecs4413.machine.service;

import ca.yorku.group12.eecs4413.machine.model.MachineStatus;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.springframework.scheduling.annotation.Scheduled;

@Component
public class CycleSimulator {

    private final MachineService machineService;

    public CycleSimulator(@Lazy MachineService machineService) {
        this.machineService = machineService;
    }

    @Scheduled(fixedDelay = 1000)
    public void checkExpiredCycles() {
        machineService.completeExpiredCycles();
    }
}
