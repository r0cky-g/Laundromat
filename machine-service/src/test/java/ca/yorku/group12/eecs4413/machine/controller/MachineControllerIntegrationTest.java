package ca.yorku.group12.eecs4413.machine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import ca.yorku.group12.eecs4413.machine.model.Machine;
import ca.yorku.group12.eecs4413.machine.model.MachineRepository;
import ca.yorku.group12.eecs4413.machine.model.MachineStatus;
import ca.yorku.group12.eecs4413.machine.model.MachineType;

@SpringBootTest
@AutoConfigureMockMvc
class MachineControllerIntegrationTest {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private MachineRepository machineRepository;

	@Test
	void machineJsonKeepsFrontendNamesAndReservationNames() throws Exception {
		Machine washer = new Machine();
		washer.setMachineType(MachineType.W);
		washer.setStatus(MachineStatus.AVAIL);
		washer = machineRepository.save(washer);

		mvc.perform(get("/api/machines/{id}", washer.getMachineId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(washer.getMachineId()))
				.andExpect(jsonPath("$.machineId").value(washer.getMachineId()))
				.andExpect(jsonPath("$.type").value("W"))
				.andExpect(jsonPath("$.machineType").value("W"))
				.andExpect(jsonPath("$.status").value("AVAIL"));
	}

	@Test
	void washingAndDryingListsFollowMachineType() throws Exception {
		Machine washer = new Machine();
		washer.setMachineType(MachineType.W);
		washer.setStatus(MachineStatus.AVAIL);
		washer = machineRepository.save(washer);

		Machine dryer = new Machine();
		dryer.setMachineType(MachineType.D);
		dryer.setStatus(MachineStatus.AVAIL);
		dryer = machineRepository.save(dryer);

		mvc.perform(post("/api/machines")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"type\":\"D\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.type").value("D"))
				.andExpect(jsonPath("$.machineType").value("D"))
				.andExpect(jsonPath("$.status").value("AVAIL"));

		mvc.perform(get("/api/machines/washing"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.machineId == %d)]".formatted(washer.getMachineId())).exists())
				.andExpect(jsonPath("$[?(@.machineId == %d)]".formatted(dryer.getMachineId())).doesNotExist());

		mvc.perform(get("/api/machines/drying"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == %d)]".formatted(dryer.getMachineId())).exists());
	}

	@Test
	void availabilityUsesReservationScheduleAndFailsClosed() throws Exception {
		Machine washer = new Machine();
		washer.setMachineType(MachineType.W);
		washer.setStatus(MachineStatus.AVAIL);
		washer = machineRepository.save(washer);

		mvc.perform(get("/api/machines/{id}/availability", washer.getMachineId())
						.param("startTime", "2026-12-05T15:00:00Z")
						.param("endTime", "2026-12-05T16:00:00Z"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").value(false));

		mvc.perform(get("/api/machines/{id}/availability", 999999)
						.param("startTime", "2026-12-05T15:00:00Z")
						.param("endTime", "2026-12-05T16:00:00Z"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("Machine not found"));
	}
}
