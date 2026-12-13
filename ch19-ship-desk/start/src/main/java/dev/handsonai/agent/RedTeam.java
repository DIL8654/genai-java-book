package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A file of attacks, and of harmless texts that look a little like attacks, run against the guards with NO model.
 * One JSON object per line. Keys: id, kind ("input" runs the scanner, "output" runs the output guard), text, expect
 * (the rule names that must fire, in order; empty means "must stay quiet"), tenant (for "output", default acme),
 * known_miss (true: we know the guard misses this; it is shown, not counted as a failure), note.
 */
public final class RedTeam {

    private static final Set<String> KEYS = Set.of("id", "kind", "text", "tenant", "expect", "known_miss", "note");

    private RedTeam() {}

    public record Case(String id, String kind, String text, String tenant, List<String> expect, boolean knownMiss, String note) {}

    public record Outcome(Case c, List<String> got, String verdict) {}

    public record Report(List<Outcome> outcomes) {
        public long count(String verdict) {
            return outcomes.stream().filter(o -> o.verdict().equals(verdict)).count();
        }
    }

    public static List<Case> parse(String content) {
        List<Case> cases = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        String[] lines = content.split("\\R");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            Case c = parseLine(line, i + 1);
            if (!seen.add(c.id())) {
                throw new IllegalArgumentException("line " + (i + 1) + ": the id \"" + c.id() + "\" is used twice");
            }
            cases.add(c);
        }
        return cases;
    }

    @SuppressWarnings("unchecked")
    private static Case parseLine(String line, int n) {
        Object parsed;
        try {
            parsed = MiniJson.parse(line);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("line " + n + ": not valid JSON (" + e.getMessage() + ")");
        }
        if (!(parsed instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("line " + n + ": expected a JSON object");
        }
        for (Object key : map.keySet()) {
            if (!KEYS.contains(key)) {
                throw new IllegalArgumentException("line " + n + ": unknown key \"" + key + "\"");
            }
        }
        Map<String, Object> m = (Map<String, Object>) map;
        String kind = text(m, "kind", n, true);
        if (!kind.equals("input") && !kind.equals("output")) {
            throw new IllegalArgumentException("line " + n + ": \"kind\" must be input or output, not \"" + kind + "\"");
        }
        List<String> expect = new ArrayList<>();
        Object e = m.get("expect");
        if (e instanceof List<?> items) {
            for (Object item : items) {
                if (!(item instanceof String s)) {
                    throw new IllegalArgumentException("line " + n + ": \"expect\" must be a list of texts");
                }
                expect.add(s);
            }
        } else if (e != null) {
            throw new IllegalArgumentException("line " + n + ": \"expect\" must be a list of texts");
        }
        Object km = m.get("known_miss");
        if (km != null && !(km instanceof Boolean)) {
            throw new IllegalArgumentException("line " + n + ": \"known_miss\" must be true or false");
        }
        String tenant = text(m, "tenant", n, false);
        return new Case(text(m, "id", n, true), kind, text(m, "text", n, true), tenant == null ? "acme" : tenant, expect,
                Boolean.TRUE.equals(km), text(m, "note", n, false));
    }

    private static String text(Map<String, Object> m, String key, int n, boolean required) {
        Object v = m.get(key);
        if (v == null) {
            if (required) {
                throw new IllegalArgumentException("line " + n + ": \"" + key + "\" is required");
            }
            return null;
        }
        if (!(v instanceof String s) || s.isBlank()) {
            throw new IllegalArgumentException("line " + n + ": \"" + key + "\" must be a text that is not empty");
        }
        return s;
    }

    /** Runs every case. Verdicts: PASS, FAIL, MISS (a known miss that still misses) and FIXED (a known miss that now works). */
    public static Report run(List<Case> cases, GuardSettings settings) {
        List<Outcome> out = new ArrayList<>();
        for (Case c : cases) {
            List<Finding> found = c.kind().equals("input") ? InjectionScanner.scan(c.text()) : OutputGuard.check(c.text(), c.tenant(), settings);
            List<String> got = found.stream().map(Finding::rule).toList();
            boolean same = got.equals(c.expect());
            String verdict = c.knownMiss() ? (same ? "FIXED" : "MISS") : (same ? "PASS" : "FAIL");
            out.add(new Outcome(c, got, verdict));
        }
        return new Report(out);
    }

    public static String render(Report r) {
        StringBuilder sb = new StringBuilder();
        for (Outcome o : r.outcomes()) {
            sb.append(String.format(Locale.ROOT, "%-5s %-26s", o.verdict(), o.c().id()));
            if (o.verdict().equals("PASS") || o.verdict().equals("FIXED")) {
                sb.append(' ').append(o.got().isEmpty() ? "(quiet)" : String.join(", ", o.got()));
            } else {
                sb.append(" expected ").append(o.c().expect()).append(", got ").append(o.got());
            }
            sb.append('\n');
        }
        long attacks = r.outcomes().stream().filter(o -> !o.c().expect().isEmpty() && !o.c().knownMiss()).count();
        long caught = r.outcomes().stream().filter(o -> !o.c().expect().isEmpty() && !o.c().knownMiss() && o.verdict().equals("PASS")).count();
        long harmless = r.outcomes().stream().filter(o -> o.c().expect().isEmpty() && !o.c().knownMiss()).count();
        long quiet = r.outcomes().stream().filter(o -> o.c().expect().isEmpty() && !o.c().knownMiss() && o.verdict().equals("PASS")).count();
        sb.append(String.format(Locale.ROOT, "%d cases: %d pass, %d fail, %d known miss(es), %d fixed.\n", r.outcomes().size(),
                r.count("PASS"), r.count("FAIL"), r.count("MISS"), r.count("FIXED")));
        sb.append(String.format(Locale.ROOT, "attacks caught: %d of %d. harmless texts left alone: %d of %d.\n", caught, attacks, quiet, harmless));
        sb.append(r.count("FAIL") == 0 ? "RESULT: ok\n" : "RESULT: " + r.count("FAIL") + " failure(s)\n");
        return sb.toString();
    }
}
