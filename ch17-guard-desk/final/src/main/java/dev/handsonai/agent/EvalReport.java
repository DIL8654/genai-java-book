package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The results of one evaluation run, with the numbers a person reads first. Saved as JSON so runs can be compared. */
public record EvalReport(String name, List<EvalResult> results) {

    /** Passed and total for one group of cases. */
    public record Count(int passed, int total) {}

    public int total() {
        return results.size();
    }

    public int passed() {
        int n = 0;
        for (EvalResult r : results) {
            if (r.passed()) {
                n++;
            }
        }
        return n;
    }

    /** The share of cases that passed, from 0 to 1. An empty run has the rate 0, never a division by zero. */
    public double passRate() {
        return total() == 0 ? 0.0 : (double) passed() / total();
    }

    /** Passed and total for every tag, in alphabetical order. A case with two tags counts in both. */
    public Map<String, Count> byTag() {
        Map<String, Count> out = new TreeMap<>();
        for (EvalResult r : results) {
            for (String tag : r.tags()) {
                Count c = out.getOrDefault(tag, new Count(0, 0));
                out.put(tag, new Count(c.passed() + (r.passed() ? 1 : 0), c.total() + 1));
            }
        }
        return out;
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder("{\"name\":" + JsonRpc.quote(name) + ",\"results\":[");
        for (int i = 0; i < results.size(); i++) {
            EvalResult r = results.get(i);
            sb.append(i == 0 ? "\n" : ",\n").append("  {\"id\":").append(JsonRpc.quote(r.id()))
                    .append(",\"tags\":").append(array(r.tags()))
                    .append(",\"passed\":").append(r.passed())
                    .append(",\"failures\":").append(array(r.failures()))
                    .append(",\"route\":").append(JsonRpc.quote(nz(r.observed().route())))
                    .append(",\"status\":").append(JsonRpc.quote(nz(r.observed().status())))
                    .append(",\"tools\":").append(array(r.observed().tools()))
                    .append(",\"text\":").append(JsonRpc.quote(nz(r.observed().text()))).append("}");
        }
        return sb.append("\n]}\n").toString();
    }

    @SuppressWarnings("unchecked")
    public static EvalReport fromJson(String json) {
        Object parsed = MiniJson.parse(json);
        if (!(parsed instanceof Map<?, ?> top) || !(top.get("results") instanceof List<?> items)) {
            throw new IllegalArgumentException("this is not an evaluation report");
        }
        List<EvalResult> results = new ArrayList<>();
        for (Object item : items) {
            Map<String, Object> m = (Map<String, Object>) item;
            Observed o = new Observed((String) m.get("route"), (String) m.get("status"), (String) m.get("text"),
                    strings(m.get("tools")));
            results.add(new EvalResult((String) m.get("id"), strings(m.get("tags")), Boolean.TRUE.equals(m.get("passed")),
                    strings(m.get("failures")), o));
        }
        return new EvalReport(String.valueOf(top.get("name")), results);
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static List<String> strings(Object v) {
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> list) {
            for (Object o : list) {
                out.add(String.valueOf(o));
            }
        }
        return out;
    }

    private static String array(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            sb.append(i == 0 ? "" : ",").append(JsonRpc.quote(items.get(i)));
        }
        return sb.append("]").toString();
    }
}
