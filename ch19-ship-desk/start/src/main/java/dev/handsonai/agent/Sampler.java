package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Turns real runs into the next evaluation cases. Every bad run is picked, because that is where the system taught us
 * something. Of the other runs, about one in {@code every} is picked, chosen by a hash of the trace id so that the same
 * traces are picked every time. A draft is NOT a test yet: a person reads it and adds the checks.
 */
public final class Sampler {

    private Sampler() {}

    public static List<Trace> pick(List<Trace> traces, int every) {
        List<Trace> out = new ArrayList<>();
        for (Trace t : traces) {
            if (!usable(t)) {
                continue;
            }
            if (t.bad() || (every > 0 && Math.floorMod(stableHash(t.id()), every) == 0)) {
                out.add(t);
            }
        }
        return out;
    }

    /** A run we cannot turn into a case has no question (a resumed run does not keep its question). */
    static boolean usable(Trace t) {
        return !t.question().isBlank() && !t.question().equals("(resumed)");
    }

    /** The same on every machine and every run: 31 times the hash so far, plus the next character. */
    static int stableHash(String s) {
        int h = 0;
        for (int i = 0; i < s.length(); i++) {
            h = 31 * h + s.charAt(i);
        }
        return h;
    }

    /**
     * One line of the evaluation file (the format of chapter 15). A run that ended well gets the route, the status and the
     * tools it used, as "what happened is what we want, until a person says otherwise". A run that went wrong gets only the
     * question: nobody should copy a failure in as the right answer.
     */
    public static String draft(Trace t) {
        boolean good = t.status().equals("DONE") || t.status().equals("REFUSED");
        StringBuilder sb = new StringBuilder("{\"id\":" + JsonRpc.quote("sample-" + t.id()) + ",\"tenant\":" + JsonRpc.quote(t.tenant())
                + ",\"question\":" + JsonRpc.quote(t.question()));
        sb.append(t.bad() ? ",\"tags\":[\"sampled\",\"review\",\"bad-run\"]" : ",\"tags\":[\"sampled\",\"review\"]");
        if (good) {
            if (!t.route().isBlank()) {
                sb.append(",\"route\":").append(JsonRpc.quote(t.route()));
            }
            sb.append(",\"status\":").append(JsonRpc.quote(t.status()));
            List<String> tools = new ArrayList<>(new LinkedHashSet<>(t.toolNames()));
            if (!tools.isEmpty()) {
                sb.append(",\"tools_called\":[");
                for (int i = 0; i < tools.size(); i++) {
                    sb.append(i == 0 ? "" : ",").append(JsonRpc.quote(tools.get(i)));
                }
                sb.append("]");
            }
        }
        return sb.append("}").toString();
    }
}
