package dev.handsonai.agent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What the guards did in real runs, counted from the guard spans of the traces: per rule and per tenant. */
public final class GuardReport {

    private GuardReport() {}

    public static String render(List<Trace> traces) {
        Map<String, int[]> rows = new TreeMap<>();
        int runsWith = 0;
        for (Trace t : traces) {
            List<Span> guards = t.ofKind("guard");
            if (!guards.isEmpty()) {
                runsWith++;
            }
            for (Span s : guards) {
                int[] row = rows.computeIfAbsent(String.format(Locale.ROOT, "%-22s %-10s", s.name(), t.tenant()), k -> new int[2]);
                row[s.status().equals("blocked") ? 0 : 1]++;
            }
        }
        if (rows.isEmpty()) {
            return "No guard events in " + traces.size() + " run(s).\n";
        }
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "guard events in %d run(s); %d run(s) had at least one\n", traces.size(), runsWith));
        sb.append(String.format(Locale.ROOT, "%-22s %-10s %8s %8s\n", "rule", "tenant", "blocked", "flagged"));
        for (Map.Entry<String, int[]> e : rows.entrySet()) {
            sb.append(String.format(Locale.ROOT, "%s %8d %8d\n", e.getKey(), e.getValue()[0], e.getValue()[1]));
        }
        return sb.toString();
    }
}
