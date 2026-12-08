package ca.yorku.group12.eecs4413.machine;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import ca.yorku.group12.eecs4413.machine.model.Machine;
import ca.yorku.group12.eecs4413.machine.model.MachineRepository;
import ca.yorku.group12.eecs4413.machine.model.MachineStatus;
import ca.yorku.group12.eecs4413.machine.model.MachineType;

@Component
class MachineCatalogSeed implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(MachineCatalogSeed.class);

	private final MachineRepository machines;

	MachineCatalogSeed(MachineRepository machines) {
		this.machines = machines;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (machines.count() > 0) {
			return;
		}
		for (int n = 0; n < 4; n++) {
			machines.save(machine(MachineType.W, "Main floor"));
			machines.save(machine(MachineType.D, "Main floor"));
		}
		log.info("Added starter washers and dryers");
	}

	private static Machine machine(MachineType type, String location) {
		Machine machine = new Machine();
		machine.setMachineType(type);
		machine.setStatus(MachineStatus.AVAIL);
		machine.setCapacity(new BigDecimal("10.00"));
		machine.setLocation(location);
		return machine;
	}
}
