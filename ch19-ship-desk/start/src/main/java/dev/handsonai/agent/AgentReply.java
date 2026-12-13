package dev.handsonai.agent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Reads the model's reply as one JSON object:
 *   {"tool": "lookup_ticket", "args": {"id": "T-1001"}}   or   {"final": "the answer"}
 * Small models often wrap the JSON in a code fence or add a sentence around it, so we take the text from the first
 * { to the last }. Anything else is Invalid, and the loop asks again.
 */
public final class AgentReply {

    private AgentReply() {}

    public static Action parse(String reply) {
        if (reply == null) {
            return new Action.Invalid("the reply was empty");
        }
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            return new Action.Invalid("there is no JSON object in the reply");
        }
        Object value;
        try {
            value = MiniJson.parse(reply.substring(start, end + 1));
        } catch (RuntimeException e) {
            return new Action.Invalid("the JSON could not be read (" + e.getMessage() + ")");
        }
        if (!(value instanceof Map<?, ?> map)) {
            return new Action.Invalid("the JSON is not an object");
        }
        if (map.get("final") instanceof String text) {
            return new Action.Finish(text);
        }
        if (map.get("tool") instanceof String tool && !tool.isBlank()) {
            Map<String, String> args = new LinkedHashMap<>();
            if (map.get("args") instanceof Map<?, ?> raw) {
                for (Map.Entry<?, ?> e : raw.entrySet()) {
                    args.put(String.valueOf(e.getKey()), text(e.getValue()));
                }
            }
            return new Action.CallTool(tool.strip(), args);
        }
        return new Action.Invalid("the object has neither \"tool\" nor \"final\"");
    }

    /** Numbers arrive as Double ("5.0"); show a whole number as 5. */
    private static String text(Object v) {
        if (v instanceof Double d && d == Math.rint(d)) {
            return String.valueOf(d.longValue());
        }
        return String.valueOf(v);
    }
}
