package dev.handsonai.agent;

import java.util.List;

/** A chat model whose every reply goes through the output guard. Put it OUTSIDE the retry: it sees only the reply that is kept. */
public final class GuardedChat implements Chat {

    private final Chat inner;
    private final RunGuard guard;

    public GuardedChat(Chat inner, RunGuard guard) {
        this.inner = inner;
        this.guard = guard;
    }

    @Override
    public String complete(List<Turn> messages) {
        return guard.beforeAnswer(inner.complete(messages));
    }
}
