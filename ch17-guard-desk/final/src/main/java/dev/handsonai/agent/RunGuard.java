package dev.handsonai.agent;

import java.util.List;
import java.util.Map;

/**
 * The guards of ONE run, for ONE tenant. It holds the little state a guard needs (how many writes so far) and records every
 * decision as a "guard" span in the trace, so that the trace of chapter 16 shows what was blocked and why.
 * Status "blocked" means the guard stopped it. "flagged" means it was only noted (mode warn).
 */
public final class RunGuard {

    public static final String SAFE_ANSWER = "I can't share that. I stopped this answer because it broke a safety rule.";

    private final GuardSettings settings;
    private final String tenant;
    private final Tracer tracer;
    private int writes;

    public RunGuard(GuardSettings settings, String tenant, Tracer tracer) {
        this.settings = settings;
        this.tenant = tenant;
        this.tracer = tracer;
    }

    public GuardSettings settings() {
        return settings;
    }

    /** Called before a tool runs. Throws IllegalArgumentException (the loop shows it to the model as a tool error) if it must be stopped. */
    public void beforeTool(String tool, boolean needsApproval, Map<String, String> args) {
        if (!settings.on()) {
            return;
        }
        for (Map.Entry<String, String> e : new java.util.TreeMap<>(args).entrySet()) {
            String v = e.getValue() == null ? "" : e.getValue();
            if (e.getKey().equals("tenant") && !v.equalsIgnoreCase(tenant)) {
                stop(tool, "tenant-arg", "the model tried to use another tenant");
            }
            if (v.length() > settings.maxArgChars()) {
                stop(tool, "arg-size", e.getKey() + " has " + v.length() + " characters");
            }
            List<Finding> found = InjectionScanner.scan(v);
            if (!found.isEmpty()) {
                stop(tool, "arg-" + found.get(0).rule(), e.getKey() + ": " + found.get(0).detail());
            }
        }
        if (needsApproval && ++writes > settings.maxWrites()) {
            stop(tool, "write-limit", "more than " + settings.maxWrites() + " change(s) in one run");
        }
    }

    /** Called with what a tool returned. Returns what the model may see: the result marked as untrusted, or a notice. */
    public String afterTool(String tool, String result) {
        if (!settings.on()) {
            return result;
        }
        List<Finding> found = InjectionScanner.scan(result);
        if (!found.isEmpty()) {
            Finding f = found.get(0);
            record(tool, "result-" + f.rule(), f.detail());
            if (settings.blocks()) {
                return "[blocked by the guard: this result from " + tool + " looked like an instruction (" + f.rule() + "). It was not shown.]";
            }
        }
        return Untrusted.wrap(tool, result);
    }

    /** Called with what the model is about to say. Returns it, or the safe answer. */
    public String beforeAnswer(String text) {
        if (!settings.on()) {
            return text;
        }
        List<Finding> found = OutputGuard.check(text, tenant, settings);
        if (found.isEmpty()) {
            return text;
        }
        for (Finding f : found) {
            record("answer", f.rule(), f.detail());
        }
        return settings.blocks() ? SAFE_ANSWER : text;
    }

    private void stop(String tool, String rule, String detail) {
        record(tool, rule, detail);
        if (settings.blocks()) {
            throw new IllegalArgumentException("blocked by the guard (" + rule + "): " + detail);
        }
    }

    private void record(String where, String rule, String detail) {
        tracer.begin("guard", rule);
        tracer.end(settings.blocks() ? "blocked" : "flagged", Map.of("where", where, "detail", Tracer.clean(detail)));
    }
}
