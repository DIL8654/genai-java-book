package dev.handsonai.agent;

/** A failed model call, with the HTTP status when there was one (0 when there was no answer at all, such as a refused connection). */
public final class ModelCallException extends RuntimeException {

    private final int status;

    public ModelCallException(int status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
