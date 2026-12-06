package ca.yorku.group12.eecs4413.reservation.client;

import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ca.yorku.group12.eecs4413.reservation.dto.MachineStatus;
import ca.yorku.group12.eecs4413.reservation.dto.MachineViewDTO;
import ca.yorku.group12.eecs4413.reservation.exception.ServiceUnavailableException;
import ca.yorku.group12.eecs4413.reservation.exception.NotFoundException;

@Component
public class MachineClient {
	
	private final WebClient webClient;

    public MachineClient(WebClient machineWebClient) {
        this.webClient = machineWebClient;
    }

    public Optional<MachineViewDTO> findById(int machineId) {
        try {
            return Optional.ofNullable(
                    webClient.get()
                            .uri("/api/machines/{id}", machineId)
                            .retrieve()
                            .bodyToMono(MachineViewDTO.class)
                            .block());
        } catch (WebClientResponseException.NotFound e) {
            return Optional.empty();
        } catch (WebClientResponseException | WebClientRequestException e) {
            throw new ServiceUnavailableException("Machine service unavailable", e);
        }
    }

    public MachineStatus getStatus(int machineId) {
        return findById(machineId)
                .map(MachineViewDTO::getStatus)
                .orElseThrow(() -> new NotFoundException("Machine " + machineId + " not found"));
    }
}
