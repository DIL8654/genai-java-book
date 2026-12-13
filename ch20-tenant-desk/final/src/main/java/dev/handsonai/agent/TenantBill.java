package dev.handsonai.agent;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/**
 * The command {@code tenant-bill [YYYY-MM-DD]}: for one day, who used what. One line for each tenant: runs, runs that the limits
 * stopped, tokens, the share of all tokens, the daily limit and the estimated cost. Cost is an estimate, like every token count here.
 */
public final class TenantBill {

    private TenantBill() {}

    public static String render(List<Trace> traces, LocalDate day, TenantLimits limits, Usage.Rates rates) {
        ZoneId zone = limits.zone();
        long from = day.atStartOfDay(zone).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
        Set<String> tenants = new TreeSet<>();
        for (Trace t : traces) {
            if (t.startMs() >= from && t.startMs() < to) {
                tenants.add(t.tenant());
            }
        }
        for (String t : new LinkedHashSet<>(limits.overrides().keySet())) {
            tenants.add(t);
        }
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "%-10s %5s %8s %9s %6s %10s %9s%n", "tenant", "runs", "limited", "tokens", "share", "limit", "cost"));
        long all = 0;
        for (String t : tenants) {
            all += TenantGate.tokensOn(traces, t, day, zone);
        }
        long runsTotal = 0;
        long limitedTotal = 0;
        double costTotal = 0;
        for (String tenant : tenants) {
            int runs = 0;
            int limited = 0;
            long in = 0;
            long out = 0;
            for (Trace t : traces) {
                if (!t.tenant().equals(tenant) || t.startMs() < from || t.startMs() >= to) {
                    continue;
                }
                if (t.status().equals("LIMITED")) {
                    limited++;
                    continue;
                }
                runs++;
                for (Span s : t.spans()) {
                    if (s.kind().equals("model")) {
                        in += s.num("tokens_in");
                        out += s.num("tokens_out");
                    }
                }
            }
            double cost = rates.cost(in, out);
            long limit = limits.dailyLimit(tenant);
            sb.append(line(tenant, runs, limited, in + out, all, limit, cost));
            runsTotal += runs;
            limitedTotal += limited;
            costTotal += cost;
        }
        sb.append(String.format(Locale.ROOT, "%-10s %5d %8d %9d %6s %10s %9.4f%n", "TOTAL", runsTotal, limitedTotal, all, all == 0 ? "-" : "100%", "", costTotal));
        return sb.toString();
    }

    private static String line(String tenant, int runs, int limited, long tokens, long all, long limit, double cost) {
        String share = all == 0 ? "-" : Math.round(100.0 * tokens / all) + "%";
        return String.format(Locale.ROOT, "%-10s %5d %8d %9d %6s %10s %9.4f%n", tenant, runs, limited, tokens, share, limit == 0 ? "-" : String.valueOf(limit), cost);
    }
}
