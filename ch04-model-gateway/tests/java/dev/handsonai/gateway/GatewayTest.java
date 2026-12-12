package dev.handsonai.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

class GatewayTest {

    private static final List<Turn> HI = List.of(Turn.user("hi"));

    private static Gateway.Options fast(int retries, Duration timeout) {
        return new Gateway.Options(retries, Duration.ofMillis(1), timeout, timeout, message -> {});
    }

    /** A fake model that follows a script, one step per call. The last step repeats. */
    private static final class Scripted implements ModelPort {
        private final List<Supplier<Flux<String>>> steps;
        final AtomicInteger calls = new AtomicInteger();

        @SafeVarargs
        Scripted(Supplier<Flux<String>>... steps) {
            this.steps = List.of(steps);
        }

        private Flux<String> next() {
            int i = Math.min(calls.getAndIncrement(), steps.size() - 1);
            return steps.get(i).get();
        }

        @Override
        public String call(List<Turn> conversation) {
            return String.join("", next().collectList().block());
        }

        @Override
        public Flux<String> stream(List<Turn> conversation) {
            return Flux.defer(this::next);
        }
    }

    private static Supplier<Flux<String>> fail(int status) {
        return () -> Flux.error(new ModelCallException(status, status + " error"));
    }

    private static Supplier<Flux<String>> tokens(String... tokens) {
        return () -> Flux.just(tokens);
    }

    @Test
    void retriesTransientFailuresThenSucceeds() {
        Scripted model = new Scripted(fail(503), fail(503), tokens("ok"));
        Gateway gateway = new Gateway(model, fast(3, Duration.ofSeconds(2)));

        assertThat(gateway.ask(HI)).isEqualTo("ok");
        assertThat(model.calls.get()).isEqualTo(3);
    }

    @Test
    void doesNotRetryABadRequest() {
        Scripted model = new Scripted(fail(400));
        Gateway gateway = new Gateway(model, fast(3, Duration.ofSeconds(2)));

        assertThatThrownBy(() -> gateway.ask(HI)).isInstanceOf(ModelCallException.class);
        assertThat(model.calls.get()).isEqualTo(1);
    }

    @Test
    void givesUpAfterTheMaximumRetries() {
        Scripted model = new Scripted(fail(503));
        Gateway gateway = new Gateway(model, fast(2, Duration.ofSeconds(2)));

        assertThatThrownBy(() -> gateway.ask(HI)).isInstanceOf(ModelCallException.class);
        assertThat(model.calls.get()).isEqualTo(3); // the first try plus two retries
    }

    @Test
    void streamingRetriesBeforeTheFirstToken() {
        Scripted model = new Scripted(fail(503), tokens("Hel", "lo"));
        Gateway gateway = new Gateway(model, fast(3, Duration.ofSeconds(2)));

        assertThat(String.join("", gateway.stream(HI).collectList().block())).isEqualTo("Hello");
        assertThat(model.calls.get()).isEqualTo(2);
    }

    @Test
    void streamingDoesNotRetryAfterTheFirstToken() {
        Supplier<Flux<String>> breaksMidway =
                () -> Flux.concat(Flux.just("Hel"), Flux.error(new ModelCallException(503, "dropped")));
        Scripted model = new Scripted(breaksMidway, tokens("Hello"));
        Gateway gateway = new Gateway(model, fast(3, Duration.ofSeconds(2)));
        List<String> seen = new ArrayList<>();

        assertThatThrownBy(() -> gateway.stream(HI).doOnNext(seen::add).blockLast())
                .isInstanceOf(ModelCallException.class);

        assertThat(seen).containsExactly("Hel"); // no repeated text
        assertThat(model.calls.get()).isEqualTo(1);
    }

    @Test
    void aSlowFirstTokenIsTimedOutAndRetried() {
        Supplier<Flux<String>> slow = () -> Flux.just("late").delaySubscription(Duration.ofSeconds(5));
        Scripted model = new Scripted(slow, tokens("ok"));
        Gateway gateway = new Gateway(model, fast(3, Duration.ofMillis(100)));

        assertThat(String.join("", gateway.stream(HI).collectList().block())).isEqualTo("ok");
        assertThat(model.calls.get()).isEqualTo(2);
    }

    @Test
    void chaosFailsTheRequestedNumberOfTimes() {
        Scripted model = new Scripted(tokens("ok"));
        Gateway gateway = new Gateway(new FlakyPort(model, 2), fast(3, Duration.ofSeconds(2)));

        assertThat(gateway.ask(HI)).isEqualTo("ok");
        assertThat(model.calls.get()).isEqualTo(1); // the flaky layer failed twice before the real model was reached
    }
}
