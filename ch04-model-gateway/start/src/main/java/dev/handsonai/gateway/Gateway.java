package dev.handsonai.gateway;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;
import reactor.util.retry.RetryBackoffSpec;

/**
 * Wraps a {@link ModelPort} and adds a timeout per attempt and retries with backoff.
 * Streaming is retried only until the first token arrives: after that, the user has already seen
 * text, and starting again would repeat it.
 */
final class Gateway {

    /** How patient the gateway is. */
    record Options(
            int maxRetries,          // tries after the first one: 3 means up to 4 attempts in all
            Duration baseDelay,      // first wait; it doubles each time, with random "jitter" added
            Duration attemptTimeout, // the longest one attempt may take. Local models can be slow to load.
            Duration firstTokenTimeout, // the longest to wait for the first token of a streamed reply
            Consumer<String> onRetry) { // called before each retry, so the caller can log it

        static Options defaults(Consumer<String> onRetry) {
            return new Options(3, Duration.ofMillis(500), Duration.ofSeconds(90), Duration.ofSeconds(60), onRetry);
        }
    }

    private final ModelPort port;
    private final Options options;

    Gateway(ModelPort port, Options options) {
        this.port = port;
        this.options = options;
    }

    private RetryBackoffSpec retry() {
        return Retry.backoff(options.maxRetries(), options.baseDelay())
                .jitter(0.5)
                .filter(TransientErrors::isTransient)
                .doBeforeRetry(signal -> options.onRetry().accept("retry " + (signal.totalRetries() + 1)
                        + " after " + signal.failure().getClass().getSimpleName() + ": " + signal.failure().getMessage()))
                // When retries run out, throw the real error, not a wrapper.
                .onRetryExhaustedThrow((spec, signal) -> signal.failure());
    }

    /** One whole answer. */
    String ask(List<Turn> conversation) {
        return Mono.fromCallable(() -> port.call(conversation))
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(options.attemptTimeout())   // inside the retry: each attempt gets its own timeout
                .retryWhen(retry())
                .block();
    }

    /** The answer a few tokens at a time. */
    Flux<String> stream(List<Turn> conversation) {
        return Flux.defer(() -> {
            AtomicBoolean started = new AtomicBoolean();
            return Flux.defer(() -> port.stream(conversation))
                    .doOnNext(token -> started.set(true))
                    // Time limit for the first token only. Each retry starts a new subscription and a new timer.
                    .timeout(Mono.delay(options.firstTokenTimeout()), token -> Mono.never())
                    // After the first token, no retry: an error goes straight to the caller.
                    .retryWhen(retry().filter(e -> !started.get() && TransientErrors.isTransient(e)));
        });
    }
}
