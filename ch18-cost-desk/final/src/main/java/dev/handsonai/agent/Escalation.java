package dev.handsonai.agent;

/**
 * Is the small model's reply good enough to keep? Cheap checks only: a reply that is empty, or that is JSON cut off in
 * the middle (a bracket or a quote that is never closed), is not. It does NOT judge if the answer is right: only a person, a
 * test or the evaluation of chapter 15 can do that.
 */
public final class Escalation {

    private Escalation() {}

    /** @return null if the reply is fine, otherwise "blank" or "cut-off" */
    public static String reason(String reply) {
        if (reply == null || reply.isBlank()) {
            return "blank";
        }
        String t = reply.trim();
        if (t.charAt(0) != '{' && t.charAt(0) != '[') {
            return null;
        }
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
            } else if (c == '"') {
                inString = true;
            } else if (c == '{' || c == '[') {
                depth++;
            } else if (c == '}' || c == ']') {
                depth--;
            }
        }
        return depth != 0 || inString ? "cut-off" : null;
    }
}
