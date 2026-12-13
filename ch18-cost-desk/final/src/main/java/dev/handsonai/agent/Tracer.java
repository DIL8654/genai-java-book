package dev.handsonai.agent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Records the spans of ONE run. Make one per run, give it to the traced chat and the traced tools, and call {@link #finish}
 * when the run ends. A span that starts while another is open is a child of that one. One run is one thread of work, so
 * this class is not made for several threads.
 */
public final class Tracer {

    /** The longest text we keep in a span or in a trace. Longer texts are cut. */
    public static final int MAX_TEXT = 200;

    private record Open(int id, int parent, String kind, String name, long start) {}

    private final String traceId;
    private final LongSupplier clock;
    private final Deque<Open> open = new ArrayDeque<>();
    private final Map<Integer, Span> done = new TreeMap<>();
    private int next;

    /** @param clock milliseconds; tests give a fake one */
    public Tracer(String traceId, LongSupplier clock) {
        this.traceId = traceId;
        this.clock = clock;
    }

    public String traceId() {
        return traceId;
    }

    /** Starts a span inside the one that is open now (if any). */
    public void begin(String kind, String name) {
        open.push(new Open(next++, open.isEmpty() ? -1 : open.peek().id(), kind, name, clock.getAsLong()));
    }

    /** Ends the span that was started last. Does nothing if none is open. */
    public void end(String status, Map<String, String> attrs) {
        if (open.isEmpty()) {
            return;
        }
        Open o = open.pop();
        done.put(o.id(), new Span(o.id(), o.parent(), o.kind(), o.name(), o.start(), clock.getAsLong(), status, new LinkedHashMap<>(attrs)));
    }

    /** Runs the body inside a span. A RuntimeException ends the span with status "error" and is thrown again. */
    public <T> T run(String kind, String name, Supplier<T> body) {
        begin(kind, name);
        try {
            T result = body.get();
            end("ok", Map.of());
            return result;
        } catch (RuntimeException e) {
            end("error", Map.of("error", describe(e)));
            throw e;
        }
    }

    /**
     * Closes the trace. A span that was never ended is closed now with status "error". The question is cleaned and cut here,
     * so that no caller can forget to do it.
     */
    public Trace finish(String tenant, String question, String route, String status) {
        while (!open.isEmpty()) {
            end("error", Map.of("error", "the span was never ended"));
        }
        List<Span> spans = new ArrayList<>(done.values());
        long start = spans.isEmpty() ? clock.getAsLong() : spans.get(0).startMs();
        return new Trace(traceId, tenant, clean(question), route == null ? "" : route, status, start, clock.getAsLong(), List.copyOf(spans));
    }

    /** Cleaned (see {@link Redactor}), on one line, and cut to {@link #MAX_TEXT} characters. */
    public static String clean(String text) {
        String s = Redactor.redact(text).replaceAll("\\s+", " ").strip();
        return s.length() <= MAX_TEXT ? s : s.substring(0, MAX_TEXT - 1) + "…";
    }

    /** The name of an exception and its cleaned message, for the "error" attribute. */
    public static String describe(Throwable e) {
        return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + clean(e.getMessage()));
    }

    /** Tool arguments as one cleaned line, keys in alphabetical order. */
    public static String argsText(Map<String, String> args) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : new TreeMap<>(args).entrySet()) {
            sb.append(sb.isEmpty() ? "" : ", ").append(e.getKey()).append('=').append(e.getValue());
        }
        return clean(sb.toString());
    }
}
