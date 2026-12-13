package dev.handsonai.agent;

import java.util.List;
import java.util.Map;

/**
 * Tries the small, cheap model first. If it fails (after its own retries), or its reply is blank or cut off, the same
 * messages go to the large model. Each decision is a "cascade" span ("kept" or "escalated", with the reason).
 * Both models should share ONE budget, so that the cascade cannot double what a run may spend.
 */
public final class CascadeChat implements Chat {

    private final Chat small;
    private final Chat large;
    private final Tracer tracer;

    public CascadeChat(Chat small, Chat large, Tracer tracer) {
        this.small = small;
        this.large = large;
        this.tracer = tracer;
    }

    @Override
    public String complete(List<Turn> messages) {
        String reply = null;
        String reason;
        try {
            reply = small.complete(messages);
            reason = Escalation.reason(reply);
        } catch (BudgetExceededException e) {
            throw e;
        } catch (ModelCallException e) {
            reason = "error";
        }
        tracer.begin("cascade", reason == null ? "kept" : "escalated");
        tracer.end("ok", reason == null ? Map.of() : Map.of("reason", reason));
        return reason == null ? reply : large.complete(messages);
    }
}
