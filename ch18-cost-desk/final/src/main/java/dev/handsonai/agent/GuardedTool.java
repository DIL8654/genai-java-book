package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A tool behind the guard: the arguments are checked before it runs, and the result is checked and marked as untrusted after. */
public final class GuardedTool implements Tool {

    private final Tool inner;
    private final RunGuard guard;

    public GuardedTool(Tool inner, RunGuard guard) {
        this.inner = inner;
        this.guard = guard;
    }

    public static List<Tool> wrapAll(List<Tool> tools, RunGuard guard) {
        List<Tool> out = new ArrayList<>();
        for (Tool t : tools) {
            out.add(new GuardedTool(t, guard));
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
        guard.beforeTool(inner.name(), inner.needsApproval(), args);
        return guard.afterTool(inner.name(), inner.run(args, context));
    }
}
