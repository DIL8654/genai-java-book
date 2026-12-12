package dev.handsonai.gateway;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

/** Decides which failures are worth trying again. */
final class TransientErrors {

    private TransientErrors() {}

    /**
     * Status codes that usually clear up by themselves: request timeout, too many requests,
     * and the server-side errors 500, 502, 503 and 504.
     */
    static boolean isTransientStatus(int status) {
        return status == 408 || status == 429 || status == 500 || status == 502 || status == 503 || status == 504;
    }

    /**
     * True when trying again can help. A wrong key (401), a wrong model (404) or a bad request (400)
     * will fail the same way every time, so retrying only wastes time and money.
     */
    static boolean isTransient(Throwable error) {
        // TODO (lab, section 4.5): return true only for failures that can clear up by themselves.
        // Look through the chain of causes (error.getCause()), because libraries wrap errors.
        //   - ModelCallException with a status above 0   use isTransientStatus(status)
        //   - TimeoutException (our own timeout) and IOException (connection refused or reset)
        // Everything else is not transient.
        throw new UnsupportedOperationException("Write isTransient, then run: ./gradlew test (in start/)");
    }
}
