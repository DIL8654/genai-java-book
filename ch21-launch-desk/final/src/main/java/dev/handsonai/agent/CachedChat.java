package dev.handsonai.agent;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A chat model that gives an answer again when the same customer sends the same messages. A hit costs no model call and
 * no budget. Every lookup is a "cache" span ("hit" or "miss") in the trace, with the tokens a hit saved.
 * Put it OUTSIDE the retry, the trace and the budget, and INSIDE the guard, so that a kept answer is checked again every time.
 */
public final class CachedChat implements Chat {

    private final Chat inner;
    private final ChatCache cache;
    private final String tenant;
    private final Tracer tracer;

    public CachedChat(Chat inner, ChatCache cache, String tenant, Tracer tracer) {
        this.inner = inner;
        this.cache = cache;
        this.tenant = tenant;
        this.tracer = tracer;
    }

    @Override
    public String complete(List<Turn> messages) {
        String key = CacheKey.of(tenant, messages);
        Optional<String> kept = cache.get(key);
        tracer.begin("cache", kept.isPresent() ? "hit" : "miss");
        if (kept.isPresent()) {
            tracer.end("ok", Map.of("tokens_in_saved", String.valueOf(Tokens.of(messages)), "tokens_out_saved", String.valueOf(Tokens.estimate(kept.get()))));
            return kept.get();
        }
        tracer.end("ok", Map.of());
        String reply = inner.complete(messages);
        if (reply != null && !reply.isBlank()) {
            cache.put(key, reply);
        }
        return reply;
    }
}
