package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Where the money and the time go, from the traces. Two tables: for each tenant, what the cache and the cascade did,
 * and for each kind of work (model call, tool), how many, how long, and how the time is spread (p50 and p95).
 * Tokens are estimates, so cost is too. Saved tokens are the tokens of the calls that the cache answered.
 */
public final class CostReport {

    private CostReport() {}

    private static final class Row {
        int calls;
        int hits;
        int misses;
        int kept;
        int escalated;
        long savedIn;
        long savedOut;
    }

    public static String render(List<Trace> traces, Usage.Rates rates) {
        Map<String, Row> byTenant = new TreeMap<>();
        Map<String, List<Long>> times = new TreeMap<>();
        boolean any = false;
        for (Trace t : traces) {
            Row row = byTenant.computeIfAbsent(t.tenant(), k -> new Row());
            row.calls += t.modelCalls();
            for (Span s : t.spans()) {
                switch (s.kind()) {
                    case "cache" -> {
                        any = true;
                        if (s.name().equals("hit")) {
                            row.hits++;
                            row.savedIn += s.num("tokens_in_saved");
                            row.savedOut += s.num("tokens_out_saved");
                        } else {
                            row.misses++;
                        }
                    }
                    case "cascade" -> {
                        any = true;
                        if (s.name().equals("kept")) {
                            row.kept++;
                        } else {
                            row.escalated++;
                        }
                    }
                    case "model", "tool" -> times.computeIfAbsent(s.kind() + " " + (s.kind().equals("model") ? "chat" : s.name()), k -> new ArrayList<>()).add(s.millis());
                    default -> { }
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        if (!any) {
            sb.append("No cache or cascade spans in ").append(traces.size()).append(" run(s). Turn the cache on (COST_CACHE=on) and run the team.\n\n");
        } else {
            sb.append(String.format(Locale.ROOT, "%-10s %6s %5s %6s %8s %7s %9s %10s %6s %9s\n", "tenant", "calls", "hits", "misses", "hit rate",
                    "kept", "escalated", "tokens saved", "", "cost saved"));
            Row total = new Row();
            for (Map.Entry<String, Row> e : byTenant.entrySet()) {
                sb.append(line(e.getKey(), e.getValue(), rates));
                Row r = e.getValue();
                total.calls += r.calls;
                total.hits += r.hits;
                total.misses += r.misses;
                total.kept += r.kept;
                total.escalated += r.escalated;
                total.savedIn += r.savedIn;
                total.savedOut += r.savedOut;
            }
            sb.append(line("TOTAL", total, rates)).append('\n');
        }
        sb.append(String.format(Locale.ROOT, "%-22s %6s %9s %7s %8s %8s\n", "where the time goes", "count", "total ms", "share", "p50 ms", "p95 ms"));
        long sum = times.values().stream().flatMap(List::stream).mapToLong(Long::longValue).sum();
        List<Map.Entry<String, List<Long>>> rows = new ArrayList<>(times.entrySet());
        rows.sort((a, b) -> Long.compare(total(b.getValue()), total(a.getValue())));
        for (Map.Entry<String, List<Long>> e : rows) {
            long all = total(e.getValue());
            sb.append(String.format(Locale.ROOT, "%-22s %6d %9d %6d%% %8d %8d\n", e.getKey(), e.getValue().size(), all,
                    sum == 0 ? 0 : Math.round(100.0 * all / sum), Health.percentile(e.getValue(), 50), Health.percentile(e.getValue(), 95)));
        }
        if (rows.isEmpty()) {
            sb.append("(no model or tool spans)\n");
        }
        return sb.toString();
    }

    private static long total(List<Long> values) {
        return values.stream().mapToLong(Long::longValue).sum();
    }

    private static String line(String name, Row r, Usage.Rates rates) {
        int lookups = r.hits + r.misses;
        String rate = lookups == 0 ? "-" : Math.round(100.0 * r.hits / lookups) + "%";
        return String.format(Locale.ROOT, "%-10s %6d %5d %6d %8s %7d %9d %10d %6s %9.4f\n", name, r.calls, r.hits, r.misses, rate, r.kept, r.escalated,
                r.savedIn + r.savedOut, "", rates.cost(r.savedIn, r.savedOut));
    }
}
