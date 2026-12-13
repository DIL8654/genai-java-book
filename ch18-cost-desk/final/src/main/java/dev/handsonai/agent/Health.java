package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Four numbers that tell you a system has started to go wrong, each with a limit. A number alone says little, so every
 * number is also shown next to the same number for the window before. Too few runs give no verdict, because three runs
 * cannot show a rate.
 */
public final class Health {

    private Health() {}

    /** @param maxBadRate share of runs that failed (0 to 1); @param maxP95Millis the time that 95 of 100 runs beat */
    public record Thresholds(double maxBadRate, long maxP95Millis, double maxAvgModelCalls, double maxModelFailRate, int minRuns) {}

    public record Result(int runs, boolean enough, double badRate, long p95Millis, double avgModelCalls, double modelFailRate,
                         List<String> alerts) {}

    public static Result check(List<Trace> traces, Thresholds limits) {
        int n = traces.size();
        if (n == 0) {
            return new Result(0, false, 0, 0, 0, 0, List.of());
        }
        int bad = 0;
        int modelCalls = 0;
        int modelFailed = 0;
        List<Long> times = new ArrayList<>();
        for (Trace t : traces) {
            bad += t.bad() ? 1 : 0;
            modelCalls += t.modelCalls();
            modelFailed += t.failedModelCalls();
            times.add(t.millis());
        }
        double badRate = (double) bad / n;
        long p95 = percentile(times, 95);
        double avgCalls = (double) modelCalls / n;
        double failRate = modelCalls == 0 ? 0 : (double) modelFailed / modelCalls;
        boolean enough = n >= limits.minRuns();
        List<String> alerts = new ArrayList<>();
        if (enough) {
            if (badRate > limits.maxBadRate()) {
                alerts.add(String.format(Locale.ROOT, "bad runs: %.0f%% of runs, above the limit of %.0f%%", badRate * 100, limits.maxBadRate() * 100));
            }
            if (p95 > limits.maxP95Millis()) {
                alerts.add("slow runs: 95 of 100 runs finish within " + p95 + " ms, above the limit of " + limits.maxP95Millis() + " ms");
            }
            if (avgCalls > limits.maxAvgModelCalls()) {
                alerts.add(String.format(Locale.ROOT, "many model calls: %.1f per run on average, above the limit of %.1f", avgCalls,
                        limits.maxAvgModelCalls()));
            }
            if (failRate > limits.maxModelFailRate()) {
                alerts.add(String.format(Locale.ROOT, "model call failures: %.0f%% of calls, above the limit of %.0f%%", failRate * 100,
                        limits.maxModelFailRate() * 100));
            }
        }
        return new Result(n, enough, badRate, p95, avgCalls, failRate, List.copyOf(alerts));
    }

    /** The nearest-rank percentile: sort, take the value at position ceil(p/100 * n). An empty list gives 0. */
    public static long percentile(List<Long> values, int p) {
        if (values.isEmpty()) {
            return 0;
        }
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int rank = (int) Math.ceil(p / 100.0 * sorted.size());
        return sorted.get(Math.max(rank, 1) - 1);
    }

    /** The window now next to the window before it. {@code before} may be null. */
    public static String render(Result now, Result before, Thresholds limits) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "%-24s %10s %10s %10s\n", "", "before", "now", "limit"));
        sb.append(row("runs", before == null ? "-" : String.valueOf(before.runs()), String.valueOf(now.runs()), "min " + limits.minRuns()));
        sb.append(row("bad runs", pct(before, true), pct(now.badRate()), pct(limits.maxBadRate())));
        sb.append(row("p95 time (ms)", before == null || before.runs() == 0 ? "-" : String.valueOf(before.p95Millis()), String.valueOf(now.p95Millis()),
                String.valueOf(limits.maxP95Millis())));
        sb.append(row("model calls per run", before == null || before.runs() == 0 ? "-" : String.format(Locale.ROOT, "%.1f", before.avgModelCalls()),
                String.format(Locale.ROOT, "%.1f", now.avgModelCalls()), String.format(Locale.ROOT, "%.1f", limits.maxAvgModelCalls())));
        sb.append(row("model call failures", pct(before, false), pct(now.modelFailRate()), pct(limits.maxModelFailRate())));
        if (!now.enough()) {
            sb.append("\nToo few runs to judge: ").append(now.runs()).append(" (need at least ").append(limits.minRuns()).append(").\n");
        } else if (now.alerts().isEmpty()) {
            sb.append("\nOK: nothing is above its limit.\n");
        } else {
            sb.append('\n');
            for (String a : now.alerts()) {
                sb.append("ALERT  ").append(a).append('\n');
            }
        }
        return sb.toString();
    }

    private static String row(String name, String before, String now, String limit) {
        return String.format(Locale.ROOT, "%-24s %10s %10s %10s\n", name, before, now, limit);
    }

    private static String pct(double rate) {
        return String.format(Locale.ROOT, "%.0f%%", rate * 100);
    }

    private static String pct(Result r, boolean bad) {
        return r == null || r.runs() == 0 ? "-" : pct(bad ? r.badRate() : r.modelFailRate());
    }
}
