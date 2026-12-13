package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A tool that records a span each time it runs: its name, its cleaned arguments, the size of the result, and any error. */
public final class TracedTool implements Tool {

    private final Tool inner;
    private final Tracer tracer;

    public TracedTool(Tool inner, Tracer tracer) {
        this.inner = inner;
        this.tracer = tracer;
    }

    public static List<Tool> wrapAll(List<Tool> tools, Tracer tracer) {
        List<Tool> out = new ArrayList<>();
        for (Tool t : tools) {
            out.add(new TracedTool(t, tracer));
        }
        return out;
    }

    @Override
    public String name() {
        return inner.name();
    }

    @Override
    public String description() {
        return inner.description();
    }

    @Override
    public List<String> params() {
        return inner.params();
    }

    @Override
    public boolean needsApproval() {
        return inner.needsApproval();
    }

    @Override
    public String run(Map<String, String> args, ToolContext context) {
        String shown = Tracer.argsText(args);
        tracer.begin("tool", inner.name());
        try {
            String result = inner.run(args, context);
            tracer.end("ok", Map.of("args", shown, "result_chars", String.valueOf(result.length())));
            return result;
        } catch (RuntimeException e) {
            tracer.end("error", Map.of("args", shown, "error", Tracer.describe(e)));
            throw e;
        }
    }
}
