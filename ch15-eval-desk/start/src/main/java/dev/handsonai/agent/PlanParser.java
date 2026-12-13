package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads the planner's reply: {"steps": [{"specialist": "kb", "task": "..."}, ...]}.
 * Like {@link AgentReply}, it takes the text from the first { to the last }, so a code fence does no harm.
 * It only reads the shape. Whether the plan is acceptable is decided by {@link PlanCheck}.
 */
public final class PlanParser {

    private PlanParser() {}

    /** Exactly one of the two fields is set. */
    public record Result(Plan plan, String problem) {}

    public static Result parse(String reply) {
        if (reply == null) {
            return new Result(null, "the reply was empty");
        }
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            return new Result(null, "there is no JSON object in the reply");
        }
        Object value;
        try {
            value = MiniJson.parse(reply.substring(start, end + 1));
        } catch (RuntimeException e) {
            return new Result(null, "the JSON could not be read (" + e.getMessage() + ")");
        }
        if (!(value instanceof Map<?, ?> map) || !(map.get("steps") instanceof List<?> raw)) {
            return new Result(null, "the object has no \"steps\" list");
        }
        List<Plan.Step> steps = new ArrayList<>();
        for (Object o : raw) {
            if (!(o instanceof Map<?, ?> m)) {
                return new Result(null, "a step is not an object");
            }
            String who = m.get("specialist") instanceof String s ? s.strip() : "";
            String task = m.get("task") instanceof String t ? t.strip() : "";
            steps.add(new Plan.Step(who, task));
        }
        return new Result(new Plan(List.copyOf(steps)), null);
    }
}
