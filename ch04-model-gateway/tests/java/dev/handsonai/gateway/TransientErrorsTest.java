package dev.handsonai.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TransientErrorsTest {

    @ParameterizedTest
    @ValueSource(ints = {408, 429, 500, 502, 503, 504})
    void serverBusyStatusesAreTransient(int status) {
        assertThat(TransientErrors.isTransientStatus(status)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 404, 422})
    void clientMistakesAreNotTransient(int status) {
        assertThat(TransientErrors.isTransientStatus(status)).isFalse();
    }

    @Test
    void aBusyServerIsTransient() {
        assertThat(TransientErrors.isTransient(new ModelCallException(503, "busy"))).isTrue();
    }

    @Test
    void aBadRequestIsNotTransient() {
        assertThat(TransientErrors.isTransient(new ModelCallException(400, "bad"))).isFalse();
    }

    @Test
    void aTimeoutIsTransient() {
        assertThat(TransientErrors.isTransient(new TimeoutException("slow"))).isTrue();
    }

    @Test
    void networkErrorsAreTransient() {
        assertThat(TransientErrors.isTransient(new IOException("connection reset"))).isTrue();
    }

    @Test
    void aWrappedCauseIsFound() {
        Throwable wrapped = new RuntimeException("library error", new ModelCallException(429, "slow down"));
        assertThat(TransientErrors.isTransient(wrapped)).isTrue();
    }

    @Test
    void aModelCallWithoutStatusDefersToItsCause() {
        Throwable refused = new ModelCallException(0, "no connection", new IOException("refused"));
        assertThat(TransientErrors.isTransient(refused)).isTrue();
    }

    @Test
    void programmingErrorsAreNotTransient() {
        assertThat(TransientErrors.isTransient(new IllegalArgumentException("bug"))).isFalse();
    }
}
