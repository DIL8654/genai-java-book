package dev.handsonai.agent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** A trace as text: a header, then every span, indented under the span it ran inside, with its time. */
public final class TraceRender {

    private TraceRender() {}

    public static String render(Trace t) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "trace %s  %s  %s  route=%s  %d ms\n", t.id(), t.tenant(), t.status(),
                t.route().isEmpty() ? "-" : t.route(), t.millis()));
        sb.append(String.format(Locale.ROOT, "  model calls %d (%d failed)  tokens in %d, out %d (estimated)  tool calls %d\n",
                t.modelCalls(), t.failedModelCalls(), t.tokensIn(), t.tokensOut(), t.toolCalls()));
        sb.append("  question: ").append(t.question()).append('\n');
        Map<Integer, Integer> depth = new HashMap<>();
        for (Span s : t.spans()) {
            int d = s.parent() < 0 ? 0 : depth.getOrDefault(s.parent(), 0) + 1;
            depth.put(s.id(), d);
            String line = String.format(Locale.ROOT, "%-11s %-16s %6d ms  %-5s %s", "  ".repeat(d + 1) + s.kind(), s.name(), s.millis(),
                    s.status(), detail(s));
            sb.append(line.stripTrailing()).append('\n');
        }
        return sb.toString();
    }

    /** One line, the oldest-first list of runs: id, tenant, status, time and counts. */
    public static String summary(Trace t) {
        return String.format(Locale.ROOT, "%-28s %-8s %-12s %6d ms  model %2d  tools %2d  %s", t.id(), t.tenant(), t.status(), t.millis(),
                t.modelCalls(), t.toolCalls(), t.question());
    }

    private static String detail(Span s) {
        if (s.attrs().containsKey("error")) {
            return "error: " + s.attrs().get("error");
        }
        return switch (s.kind()) {
            case "model" -> "in " + s.num("tokens_in") + ", out " + s.num("tokens_out");
            case "tool" -> "args " + s.attrs().getOrDefault("args", "") + ", result " + s.num("result_chars") + " chars";
            default -> "";
        };
    }
}
