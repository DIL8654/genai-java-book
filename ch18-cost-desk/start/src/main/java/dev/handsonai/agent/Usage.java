package dev.handsonai.agent;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What each tenant used: runs, model calls, tokens and cost. Tokens are estimates (four characters each), so the cost is too. */
public final class Usage {

    private Usage() {}

    /** Price per 1000 tokens, in any unit you like (dollars, kroner, "units"). A local model costs 0. */
    public record Rates(double inPer1k, double outPer1k) {
        public double cost(long tokensIn, long tokensOut) {
            return tokensIn / 1000.0 * inPer1k + tokensOut / 1000.0 * outPer1k;
        }
    }

    public record Row(int runs, int badRuns, int modelCalls, int toolCalls, long tokensIn, long tokensOut, long millis, double cost) {

        static final Row ZERO = new Row(0, 0, 0, 0, 0, 0, 0, 0);

        Row plus(Row o) {
            return new Row(runs + o.runs, badRuns + o.badRuns, modelCalls + o.modelCalls, toolCalls + o.toolCalls, tokensIn + o.tokensIn,
                    tokensOut + o.tokensOut, millis + o.millis, cost + o.cost);
        }

        public long averageMillis() {
            return runs == 0 ? 0 : millis / runs;
        }
    }

    /** One row per tenant, in alphabetical order. */
    public static Map<String, Row> byTenant(List<Trace> traces, Rates rates) {
        Map<String, Row> out = new TreeMap<>();
        for (Trace t : traces) {
            Row one = new Row(1, t.bad() ? 1 : 0, t.modelCalls(), t.toolCalls(), t.tokensIn(), t.tokensOut(), t.millis(),
                    rates.cost(t.tokensIn(), t.tokensOut()));
            out.merge(t.tenant(), one, Row::plus);
        }
        return out;
    }

    public static Row total(Map<String, Row> rows) {
        Row sum = Row.ZERO;
        for (Row r : rows.values()) {
            sum = sum.plus(r);
        }
        return sum;
    }

    public static String render(Map<String, Row> rows) {
        StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%-10s %5s %4s %6s %6s %10s %10s %7s %9s\n", "tenant", "runs", "bad",
                "model", "tools", "tokens in", "tokens out", "avg ms", "cost"));
        rows.forEach((tenant, r) -> sb.append(line(tenant, r)));
        sb.append(line("TOTAL", total(rows)));
        return sb.toString();
    }

    private static String line(String name, Row r) {
        return String.format(Locale.ROOT, "%-10s %5d %4d %6d %6d %10d %10d %7d %9.4f\n", name, r.runs(), r.badRuns(), r.modelCalls(),
                r.toolCalls(), r.tokensIn(), r.tokensOut(), r.averageMillis(), r.cost());
    }
}
