package dev.handsonai.agent;

import java.util.Map;

/**
 * One piece of work inside a run, with its start and end. {@code kind} is "run" (the whole request), "model" (one call to
 * the chat model, a retry is its own span) or "tool" (one tool that ran). {@code parent} is the id of the span it ran inside,
 * or -1 for the root. {@code status} is "ok" or "error". {@code attrs} holds small facts as text: sizes, counts, names.
 * It never holds what was said to the model or what the model said.
 */
public record Span(int id, int parent, String kind, String name, long startMs, long endMs, String status, Map<String, String> attrs) {

    public long millis() {
        return endMs - startMs;
    }

    public boolean ok() {
        return status.equals("ok");
    }

    /** A number kept in attrs, or 0 when it is missing or is not a number. */
    public long num(String key) {
        String v = attrs.get(key);
        if (v == null) {
            return 0;
        }
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
