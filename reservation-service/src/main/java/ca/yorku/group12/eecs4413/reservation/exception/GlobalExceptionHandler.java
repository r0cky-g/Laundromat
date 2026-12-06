package ca.yorku.group12.eecs4413.reservation.exception;

import java.sql.SQLException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(NotFoundException e) {
        return build(HttpStatus.NOT_FOUND, e.getMessage());		// 404
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<Map<String, String>> handleConflict(ConflictException e) {
        return build(HttpStatus.CONFLICT, e.getMessage());		// 409
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(BadRequestException e) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage());	// 400
    }

    @ExceptionHandler(PaymentFailedException.class)
    public ResponseEntity<Map<String, String>> handlePaymentFailed(PaymentFailedException e) {
        return build(HttpStatus.PAYMENT_REQUIRED, e.getMessage());   // 402
    }

    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<Map<String, String>> handleUnavailable(ServiceUnavailableException e) {
        log.error("Downstream service unavailable", e);
        return build(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());   // 503
    }

    // Safety net: DB constraint failures that weren't translated in the service
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleDataIntegrity(DataIntegrityViolationException e) {
        if (isSqlState(e, "23P01"))   // exclusion constraint: overlapping reservation
            return build(HttpStatus.CONFLICT, "That time slot is already booked");
        if (isSqlState(e, "23514"))   // check constraint
            return build(HttpStatus.BAD_REQUEST, "Reservation violates a booking rule");
        log.error("Unhandled data integrity violation", e);
        return build(HttpStatus.CONFLICT, "Request conflicts with existing data");
    }

    private boolean isSqlState(Throwable e, String state) {
        for (Throwable t = e; t != null; t = t.getCause())
            if (t instanceof SQLException sql && state.equals(sql.getSQLState())) return true;
        return false;
    }

    private ResponseEntity<Map<String, String>> build(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
