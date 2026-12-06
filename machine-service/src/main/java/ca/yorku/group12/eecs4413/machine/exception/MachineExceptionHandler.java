package ca.yorku.group12.eecs4413.machine.exception;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class MachineExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(MachineExceptionHandler.class);

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Map<String, String>> handleUnexpected(Exception exception) {
		if (exception instanceof ErrorResponse error) {
			HttpStatusCode status = error.getStatusCode();
			String detail = error.getBody() == null ? null : error.getBody().getDetail();
			if (detail == null || detail.isBlank()) {
				detail = "Request could not be processed";
			}
			return ResponseEntity.status(status).body(Map.of("error", detail));
		}
		log.error("Machine request failed", exception);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(Map.of("error", "Machine service could not complete the request"));
	}
}
