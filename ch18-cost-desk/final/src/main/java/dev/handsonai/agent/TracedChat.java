package dev.handsonai.agent;

import java.util.List;
import java.util.Map;

/**
 * A chat model that records every call as a span: how many tokens went in, how many came out (both estimated with the
 * four-characters rule), how long it took, and whether it failed. It stores sizes, never the text.
 * Put it INSIDE the retry, so that every attempt is its own span, and OUTSIDE the budget, so that a budget stop is seen too.
 */
public final class TracedChat implements Chat {

    private final Chat inner;
    private final Tracer tracer;

    public TracedChat(Chat inner, Tracer tracer) {
        this.inner = inner;
        this.tracer = tracer;
    }

    @Override
    public String complete(List<Turn> messages) {
        int in = Tokens.of(messages);
        tracer.begin("model", "chat");
        try {
            String reply = inner.complete(messages);
            tracer.end("ok", Map.of("tokens_in", String.valueOf(in), "tokens_out", String.valueOf(Tokens.estimate(reply))));
            return reply;
        } catch (RuntimeException e) {
            tracer.end("error", Map.of("tokens_in", String.valueOf(in), "error", Tracer.describe(e)));
            throw e;
        }
    }
}
