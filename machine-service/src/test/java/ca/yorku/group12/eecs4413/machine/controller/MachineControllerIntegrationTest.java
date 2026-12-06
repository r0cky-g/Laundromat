package ca.yorku.group12.eecs4413.machine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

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
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@SpringBootTest(properties = "jwt.secret=" + MachineControllerIntegrationTest.JWT_SECRET)
@AutoConfigureMockMvc
class MachineControllerIntegrationTest {
    static final String JWT_SECRET = "test-machine-service-jwt-secret-32-bytes";

    private String bearer(String role) {
        var key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
        return "Bearer " + Jwts.builder().subject("1").claim("role", role)
                .expiration(Date.from(Instant.now().plusSeconds(60))).signWith(key).compact();
    }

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

		mvc.perform(post("/api/machines").header("Authorization", bearer("ADMIN"))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"type\":\"D\",\"capacity\":10,\"location\":\"Test laundromat\"}"))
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
    void administratorsCanEditAndDeactivateMachines() throws Exception {
        Machine washer = new Machine();
        washer.setMachineType(MachineType.W);
        washer.setStatus(MachineStatus.AVAIL);
        int id = machineRepository.save(washer).getMachineId();

        mvc.perform(patch("/api/machines/{id}", id)
                .header("Authorization", bearer("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":12,\"location\":\"Room A\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/machines/{id}", id)
                .header("Authorization", bearer("ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"capacity\":12,\"location\":\"Room A\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(patch("/api/machines/{id}/status", id).param("status", "OUT_OF_SERVICE"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/machines/{id}/status", id).param("status", "OUT_OF_SERVICE")
                .header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/machines/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(12))
                .andExpect(jsonPath("$.location").value("Room A"))
                .andExpect(jsonPath("$.status").value("OUT_OF_SERVICE"));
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
