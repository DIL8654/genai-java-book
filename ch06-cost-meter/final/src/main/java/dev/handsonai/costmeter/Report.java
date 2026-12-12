package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Turns ledger entries into a table: calls, tokens and cost per tenant. Optionally re-prices them on another model. */
public final class Report {

    private Report() {}

    private record Totals(long calls, long input, long output, BigDecimal cost) {
        Totals add(Entry e, BigDecimal cost) {
            return new Totals(calls + 1, input + e.inputTokens(), output + e.outputTokens(), this.cost.add(cost));
        }
    }

    /** `asModel` may be null. If set, the last column shows what the same tokens would cost on that model. */
    public static String render(List<Entry> entries, PriceTable prices, String asModel) {
        Map<String, Totals> byTenant = new TreeMap<>();
        Map<String, Totals> hypothetical = new TreeMap<>();
        for (Entry e : entries) {
            byTenant.merge(e.tenant(), new Totals(0, 0, 0, BigDecimal.ZERO).add(e, e.cost()),
                    (a, b) -> a.add(e, e.cost()));
            if (asModel != null) {
                BigDecimal alt = CostCalculator.cost(new Usage(e.inputTokens(), e.outputTokens()), prices.priceFor(asModel));
                hypothetical.merge(e.tenant(), new Totals(0, 0, 0, BigDecimal.ZERO).add(e, alt), (a, b) -> a.add(e, alt));
            }
        }
        StringBuilder out = new StringBuilder();
        out.append(String.format("%-12s %6s %10s %10s %14s%s%n", "Tenant", "Calls", "Input", "Output", "Cost (USD)",
                asModel == null ? "" : String.format(" %20s", "As " + asModel)));
        Totals all = new Totals(0, 0, 0, BigDecimal.ZERO);
        BigDecimal allAlt = BigDecimal.ZERO;
        for (var t : byTenant.entrySet()) {
            Totals v = t.getValue();
            all = new Totals(all.calls + v.calls, all.input + v.input, all.output + v.output, all.cost.add(v.cost));
            String alt = "";
            if (asModel != null) {
                BigDecimal a = hypothetical.get(t.getKey()).cost;
                allAlt = allAlt.add(a);
                alt = String.format(" %20s", money(a));
            }
            out.append(String.format("%-12s %6d %10d %10d %14s%s%n", t.getKey(), v.calls, v.input, v.output, money(v.cost), alt));
        }
        out.append(String.format("%-12s %6d %10d %10d %14s%s%n", "TOTAL", all.calls, all.input, all.output, money(all.cost),
                asModel == null ? "" : String.format(" %20s", money(allAlt))));
        return out.toString();
    }

    public static String money(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP).toPlainString();
    }
}
