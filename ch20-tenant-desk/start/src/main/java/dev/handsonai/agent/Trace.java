package dev.handsonai.agent;

import java.util.List;
import java.util.Set;

/**
 * Everything we keep about one run: who asked, how it ended, and the spans in the order they started. The question is
 * stored already cleaned (see {@link Redactor}). Answers and prompts are not stored at all.
 */
public record Trace(String id, String tenant, String question, String route, String status, long startMs, long endMs,
                    List<Span> spans) {

    /** End statuses that mean the system failed. STOPPED (waiting for a person) and REFUSED are normal. */
    private static final Set<String> BAD = Set.of("FAILED", "OVER_BUDGET", "BAD_PLAN", "ERROR");

    public long millis() {
        return endMs - startMs;
    }

    public boolean bad() {
        return BAD.contains(status);
    }

    public List<Span> ofKind(String kind) {
        return spans.stream().filter(s -> s.kind().equals(kind)).toList();
    }

    public int modelCalls() {
        return ofKind("model").size();
    }

    public int failedModelCalls() {
        return (int) ofKind("model").stream().filter(s -> !s.ok()).count();
    }

    public int toolCalls() {
        return ofKind("tool").size();
    }

    public long tokensIn() {
        return ofKind("model").stream().mapToLong(s -> s.num("tokens_in")).sum();
    }

    public long tokensOut() {
        return ofKind("model").stream().mapToLong(s -> s.num("tokens_out")).sum();
    }

    /** The names of the tools that ran, in order. A tool that ran twice shows twice. */
    public List<String> toolNames() {
        return ofKind("tool").stream().map(Span::name).toList();
    }
}
