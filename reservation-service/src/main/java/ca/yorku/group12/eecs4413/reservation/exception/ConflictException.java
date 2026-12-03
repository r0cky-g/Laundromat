package ca.yorku.group12.eecs4413.reservation.exception;

public class ConflictException extends RuntimeException {
	public ConflictException(String message) {
        super(message);
    }
}
