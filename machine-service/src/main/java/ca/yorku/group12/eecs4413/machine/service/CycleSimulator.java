package ca.yorku.group12.eecs4413.machine.service;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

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
