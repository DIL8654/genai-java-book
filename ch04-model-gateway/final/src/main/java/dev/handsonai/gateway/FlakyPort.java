package dev.handsonai.gateway;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import reactor.core.publisher.Flux;

/**
 * A port that fails on purpose: the first {@code failFirst} calls fail with "503 Service Unavailable",
 * then calls pass through. Used by the {@code --chaos} option and by tests, so you can watch
 * retries work without waiting for a real outage.
 */
final class FlakyPort implements ModelPort {

    private final ModelPort inner;
    private final int failFirst;
    private final AtomicInteger calls = new AtomicInteger();

    FlakyPort(ModelPort inner, int failFirst) {
        this.inner = inner;
        this.failFirst = failFirst;
    }

    private void maybeFail() {
        if (calls.incrementAndGet() <= failFirst) {
            throw new ModelCallException(503, "503 Service Unavailable (chaos)");
        }
    }

    @Override
    public String call(List<Turn> conversation) {
        maybeFail();
        return inner.call(conversation);
    }

    @Override
    public Flux<String> stream(List<Turn> conversation) {
        return Flux.defer(() -> {
            maybeFail();
            return inner.stream(conversation);
        });
    }
}
