package ca.yorku.group12.eecs4413.advancefeature;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class LaundryAssistantController {
    private static final Logger LOGGER = LoggerFactory.getLogger(LaundryAssistantController.class);

    private static final ZoneId LAUNDRY_TIME_ZONE = ZoneId.of("America/Toronto");

    // Tell Gemini how to answer laundry and pricing questions.
    private static final String INSTRUCTIONS = """
            You are the friendly Absolute Laundry chat assistant. Respond naturally to greetings
            and give concise answers to everyday questions. For laundry questions, give practical
            advice about washing, drying, care labels and basic stain pretreatment before washing.
            Do not imply that the machines offer a special stain-removal service. Recommend following the
            garment care label when it applies. Today's date in Toronto is %s (YYYY-MM-DD).
            Use that date when asked about today. Absolute Laundry charges CAD $5.00 per hour
            for both washers and dryers, prorated by the reserved minutes, plus 13 percent tax.
            Reservations must be at least 30 minutes. If asked to book a shorter slot, explain the
            30-minute minimum and give its price. A 30-minute reservation costs CAD $2.83 and
            a 60-minute reservation costs CAD $5.65 including tax.
            For any other estimates, round the subtotal and tax separately to the nearest cent.
            The total shown on the reservation is the actual charge.
            You cannot access accounts, live machine status
            or bookings. Never claim to take actions.
            """;

    private final RestClient client;
    private final String apiKey;
    private final String model;

    public LaundryAssistantController(@Value("${assistant.api-key}") String apiKey,
            @Value("${assistant.model}") String model, @Value("${assistant.api-url}") String apiUrl) {
        this.apiKey = apiKey;
        this.model = model;

        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(20_000);
        this.client = RestClient.builder().baseUrl(apiUrl).requestFactory(factory).build();
    }

    @PostMapping("/api/assistant/chat")
    public Answer chat(@RequestBody Question request) {
        if (request.question() == null || request.question().isBlank() || request.question().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a question of up to 500 characters.");
        }
        if (apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The assistant is not configured.");
        }

        // Use today's date in Toronto for each request.
        String instructions = INSTRUCTIONS.formatted(LocalDate.now(LAUNDRY_TIME_ZONE));
        try {
            var response = client.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "systemInstruction", Map.of("parts", List.of(Map.of("text", instructions))),
                            "contents", List.of(Map.of("role", "user",
                                    "parts", List.of(Map.of("text", request.question().strip())))),
                            "generationConfig", Map.of("maxOutputTokens", 512)))
                    .retrieve()
                    .body(ModelResponse.class);
            if (response != null && response.candidates() != null && !response.candidates().isEmpty()) {
                var content = response.candidates().getFirst().content();
                if (content != null && content.parts() != null) {
                    var answer = new StringBuilder();
                    for (var part : content.parts()) {
                        // Show only the text meant for the user.
                        if (Boolean.TRUE.equals(part.thought()) || part.text() == null || part.text().isBlank()) continue;
                        if (!answer.isEmpty()) answer.append("\n\n");
                        answer.append(part.text().strip());
                    }
                    if (!answer.isEmpty()) return new Answer(answer.toString());
                }
            }
        } catch (RestClientResponseException failure) {
            LOGGER.warn("Gemini rejected the request with HTTP {}", failure.getStatusCode().value());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The model service could not answer.");
        } catch (RestClientException failure) {
            LOGGER.warn("Gemini request or response processing failed: {}", failure.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The model service could not answer.");
        }
        LOGGER.warn("Gemini returned no displayable answer.");
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The model did not return an answer.");
    }

    public record Question(String question) {}
    public record Answer(String answer) {}
    private record ModelResponse(List<Candidate> candidates) {}
    private record Candidate(Content content) {}
    private record Content(List<Part> parts) {}
    private record Part(String text, Boolean thought) {}
}
