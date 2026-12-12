package dev.handsonai.context;

import java.util.List;

/** Keeps a long conversation inside a budget by summarising its oldest part. */
public final class Compactor {

    /** @param summarised true if older turns were folded into the summary; failed true if the summary step threw */
    public record Result(Conversation conversation, boolean summarised, boolean failed) {}

    private Compactor() {}

    /**
     * If the conversation fits in {@code budget} tokens, return it unchanged. Otherwise keep the newest turns
     * that fit in half the budget, and fold everything older into the summary. If the summarizer fails, the
     * old turns are dropped and the previous summary stays. That loses detail, but the call can still go on.
     */
    public static Result compact(Conversation c, int budget, Summarizer summarizer) {
        if (c.tokens() <= budget) {
            return new Result(c, false, false);
        }
        List<Turn> keep = HistoryWindow.trim(c.recent(), budget / 2);
        List<Turn> older = c.recent().subList(0, c.recent().size() - keep.size());
        if (older.isEmpty()) {
            return new Result(c, false, false);
        }
        try {
            String summary = summarizer.summarize(c.summary(), older);
            return new Result(new Conversation(summary, keep), true, false);
        } catch (RuntimeException e) {
            return new Result(new Conversation(c.summary(), keep), false, true);
        }
    }
}
