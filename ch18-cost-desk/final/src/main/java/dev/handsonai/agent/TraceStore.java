package dev.handsonai.agent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Traces on disk: one JSON object per line, appended as runs end. A file you can read, grep and copy. */
public final class TraceStore {

    /** Real runs. */
    public static final String TRACES = "traces.jsonl";
    /** Runs of the evaluation set, kept apart so that they never count as real traffic. */
    public static final String EVAL_TRACES = "eval-traces.jsonl";

    private TraceStore() {}

    public static void append(Path file, Trace t) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, toJson(t) + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            // A trace that cannot be written must never break the run it describes.
            System.err.println("warning: could not write the trace to " + file + " (" + e.getMessage() + ")");
        }
    }

    /** Every trace in the file, oldest first. A file that does not exist has no traces. */
    public static List<Trace> readAll(Path file) {
        if (!Files.exists(file)) {
            return List.of();
        }
        try {
            List<Trace> out = new ArrayList<>();
            int n = 0;
            for (String line : Files.readAllLines(file)) {
                n++;
                if (line.isBlank()) {
                    continue;
                }
                try {
                    out.add(fromJson(line));
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException(file.getFileName() + ", line " + n + ": " + e.getMessage());
                }
            }
            return out;
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot read " + file + ": " + e.getMessage());
        }
    }

    /**
     * "last" is the newest trace. Otherwise the id, or a start of an id (then the newest trace that starts with it).
     * A wrong name is one clear message that lists the newest ids.
     */
    public static Trace find(List<Trace> traces, String name) {
        if (traces.isEmpty()) {
            throw new IllegalArgumentException("there are no traces yet: run the team once first");
        }
        if (name.equals("last")) {
            return traces.getLast();
        }
        Trace found = null;
        for (Trace t : traces) {
            if (t.id().equals(name)) {
                return t;
            }
            if (t.id().startsWith(name)) {
                found = t;
            }
        }
        if (found == null) {
            List<String> ids = traces.subList(Math.max(0, traces.size() - 5), traces.size()).stream().map(Trace::id).toList();
            throw new IllegalArgumentException("no trace with id " + name + ". The newest ids: " + String.join(", ", ids));
        }
        return found;
    }

    public static String toJson(Trace t) {
        StringBuilder sb = new StringBuilder("{\"id\":" + JsonRpc.quote(t.id()) + ",\"tenant\":" + JsonRpc.quote(t.tenant())
                + ",\"question\":" + JsonRpc.quote(t.question()) + ",\"route\":" + JsonRpc.quote(t.route())
                + ",\"status\":" + JsonRpc.quote(t.status()) + ",\"start\":" + t.startMs() + ",\"end\":" + t.endMs() + ",\"spans\":[");
        for (int i = 0; i < t.spans().size(); i++) {
            Span s = t.spans().get(i);
            sb.append(i == 0 ? "" : ",").append("{\"id\":").append(s.id()).append(",\"parent\":").append(s.parent())
                    .append(",\"kind\":").append(JsonRpc.quote(s.kind())).append(",\"name\":").append(JsonRpc.quote(s.name()))
                    .append(",\"start\":").append(s.startMs()).append(",\"end\":").append(s.endMs())
                    .append(",\"status\":").append(JsonRpc.quote(s.status()))
                    .append(",\"attrs\":").append(JsonRpc.stringObject(s.attrs())).append("}");
        }
        return sb.append("]}").toString();
    }

    @SuppressWarnings("unchecked")
    public static Trace fromJson(String json) {
        Object parsed = MiniJson.parse(json);
        if (!(parsed instanceof Map<?, ?> top) || !(top.get("spans") instanceof List<?> items)) {
            throw new IllegalArgumentException("this is not a trace");
        }
        List<Span> spans = new ArrayList<>();
        for (Object item : items) {
            Map<String, Object> m = (Map<String, Object>) item;
            Map<String, String> attrs = new LinkedHashMap<>();
            if (m.get("attrs") instanceof Map<?, ?> a) {
                a.forEach((k, v) -> attrs.put(String.valueOf(k), String.valueOf(v)));
            }
            spans.add(new Span(num(m.get("id")), num(m.get("parent")), String.valueOf(m.get("kind")), String.valueOf(m.get("name")),
                    numLong(m.get("start")), numLong(m.get("end")), String.valueOf(m.get("status")), attrs));
        }
        return new Trace(String.valueOf(top.get("id")), String.valueOf(top.get("tenant")), String.valueOf(top.get("question")),
                String.valueOf(top.get("route")), String.valueOf(top.get("status")), numLong(top.get("start")), numLong(top.get("end")), List.copyOf(spans));
    }

    private static int num(Object v) {
        return (int) numLong(v);
    }

    private static long numLong(Object v) {
        return v instanceof Number n ? n.longValue() : 0;
    }
}
