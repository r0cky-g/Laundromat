package ca.yorku.group12.eecs4413.payment.exception;

public class Exceptions {

	private Exceptions() {
	}

	/** HTTP 400 */
	public static class BadRequestException extends RuntimeException {
		public BadRequestException(String message) { super(message); }
	}

	/** HTTP 404 */
	public static class NotFoundException extends RuntimeException {
		public NotFoundException(String message) { super(message); }
	}

	/** HTTP 409 */
	public static class ConflictException extends RuntimeException {
		public ConflictException(String message) { super(message); }
	}

	/** HTTP 503: another service this one depends on cannot be reached. */
	public static class ServiceUnavailableException extends RuntimeException {
		public ServiceUnavailableException(String message, Throwable cause) { super(message, cause); }
	}
}
