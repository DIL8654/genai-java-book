package dev.handsonai.gateway;

/**
 * A model call failed. {@code status} is the HTTP status, or 0 when there was none
 * (for example, the connection was refused). Every adapter turns its library's errors
 * into this one type, so the retry logic does not need to know any library.
 */
public class ModelCallException extends RuntimeException {

    private final int status;

    public ModelCallException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public ModelCallException(int status, String message) {
        this(status, message, null);
    }

    public int status() {
        return status;
    }
}
