package ca.yorku.group12.eecs4413.machine.controller;

import ca.yorku.group12.eecs4413.machine.model.Machine;
import ca.yorku.group12.eecs4413.machine.model.MachineStatus;
import ca.yorku.group12.eecs4413.machine.model.MachineType;
import ca.yorku.group12.eecs4413.machine.service.MachineService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/machines")
public class MachineController {

	private final MachineService machineService;

	public MachineController(MachineService machineService) {
		this.machineService = machineService;
	}

	@GetMapping("/{machineId}")
	public ResponseEntity<?> getMachine(@PathVariable int machineId) {
		Machine machine = machineService.getMachine(machineId);
		return machine != null
				? ResponseEntity.ok(machine)
				: error(HttpStatus.NOT_FOUND, "Machine not found");
	}

	@GetMapping
	public ResponseEntity<List<Machine>> getAllMachines() {
		return ResponseEntity.ok(machineService.getAllMachines());
	}

	@GetMapping("/available")
	public ResponseEntity<List<Machine>> getAvailableMachines() {
		return ResponseEntity.ok(machineService.getAvailableMachines());
	}

	@GetMapping("/washing")
	public ResponseEntity<List<Machine>> getWashingMachines() {
		return ResponseEntity.ok(machineService.getMachinesByType(MachineType.W));
	}

	@GetMapping("/drying")
	public ResponseEntity<List<Machine>> getDryingMachines() {
		return ResponseEntity.ok(machineService.getMachinesByType(MachineType.D));
	}

	@PatchMapping("/{machineId}/status")
	public ResponseEntity<?> updateMachineStatus(
			@PathVariable int machineId,
			@RequestParam MachineStatus status) {
		return machineService.updateMachineStatus(machineId, status)
				? ResponseEntity.ok().build()
				: error(HttpStatus.NOT_FOUND, "Machine not found");
	}


	@PostMapping
	public ResponseEntity<?> createMachine(@RequestBody Machine machine) {
	
		if (machine.getMachineType() == null) {
			return error(HttpStatus.BAD_REQUEST, "Machine type is required");
		}
	
		if (machine.getCapacity() == null
				|| machine.getCapacity().compareTo(BigDecimal.ZERO) <= 0) {
			return error(HttpStatus.BAD_REQUEST, "Capacity must be greater than zero");
		}
	
		if (machine.getLocation() == null
				|| machine.getLocation().isBlank()) {
			return error(HttpStatus.BAD_REQUEST, "Location is required");
		}
	
		return ResponseEntity.ok(machineService.createMachine(machine));
	}
	

	@DeleteMapping("/{machineId}")
	public ResponseEntity<?> deleteMachine(@PathVariable int machineId) {
		return machineService.removeMachine(machineId)
				? ResponseEntity.noContent().build()
				: error(HttpStatus.NOT_FOUND, "Machine not found");
	}

	@GetMapping("/{machineId}/availability")
	public ResponseEntity<?> checkAvailability(
			@PathVariable int machineId,
			@RequestParam Instant startTime,
			@RequestParam Instant endTime) {
		if (machineService.getMachine(machineId) == null) {
			return error(HttpStatus.NOT_FOUND, "Machine not found");
		}
		return ResponseEntity.ok(machineService.checkAvailability(machineId, startTime, endTime));
	}

	@PostMapping("/{machineId}/start")
	public ResponseEntity<?> startCycle(
			@PathVariable int machineId,
			@RequestParam int duration) {
		Machine machine = machineService.getMachine(machineId);
		if (machine == null) {
			return error(HttpStatus.NOT_FOUND, "Machine not found");
		}
		if (duration <= 0) {
			return error(HttpStatus.BAD_REQUEST, "Duration must be greater than zero");
		}
		if (machine.getStatus() != MachineStatus.RES) {
			return error(HttpStatus.BAD_REQUEST, "Machine must be reserved before a cycle can start");
		}
		return machineService.startCycle(machineId, duration)
				? ResponseEntity.ok("Cycle started")
				: error(HttpStatus.BAD_REQUEST, "Unable to start cycle");
	}

	@PostMapping("/{machineId}/complete")
	public ResponseEntity<?> completeCycle(@PathVariable int machineId) {
		Machine machine = machineService.getMachine(machineId);
		if (machine == null) {
			return error(HttpStatus.NOT_FOUND, "Machine not found");
		}
		if (machine.getStatus() != MachineStatus.IN_USE) {
			return error(HttpStatus.BAD_REQUEST, "Machine is not in use");
		}
		return machineService.completeCycle(machineId)
				? ResponseEntity.ok("Cycle completed")
				: error(HttpStatus.BAD_REQUEST, "Unable to complete cycle");
	}

	@PostMapping("/{machineId}/maintenance")
	public ResponseEntity<?> reportMaintenance(@PathVariable int machineId) {
		Machine machine = machineService.getMachine(machineId);
		if (machine == null) {
			return error(HttpStatus.NOT_FOUND, "Machine not found");
		}
		if (machine.getStatus() == MachineStatus.IN_USE
        || machine.getStatus() == MachineStatus.RES) {
			return error(HttpStatus.BAD_REQUEST, "Cannot report maintenance while a cycle is running");
		}
		return machineService.reportMaintenance(machineId)
				? ResponseEntity.ok("Machine reported for maintenance")
				: error(HttpStatus.BAD_REQUEST, "Unable to report maintenance");
	}

	private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
		return ResponseEntity.status(status).body(Map.of("error", message));
	}
}
