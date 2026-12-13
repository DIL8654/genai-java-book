package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Which of the tools a server offers become tools of the agent. THE LAB of this chapter.
 *
 * A server's tool list is text from outside, and it ends up in the prompt. So we decide, not the server.
 * Return one {@link Decision} for each offered tool, in the same order, using these rules. For each tool check in this order:
 *   1. The name does not match NAME ([a-z][a-z0-9_]{0,39}):    rejected, reason "invalid name"
 *   2. The name is in localNames (a local tool has it):          rejected, reason "name clashes with a local tool"
 *   3. The name is not in policy.allow():                        rejected, reason "not on the allow list"
 *   4. The name was already admitted earlier in the list:        rejected, reason "duplicate name"
 * Otherwise it is admitted, with reason "ok", and:
 *   - needsApproval is true unless the name is in policy.readOnly()
 *   - the description has every run of white space (including new lines) replaced by one space, is stripped, and if it
 *     is longer than policy.maxDescriptionChars() it is cut to that length, ending in "..." (so the whole text has exactly that length)
 *   - params keeps only the argument names that match ARG ([A-Za-z_][A-Za-z0-9_]{0,39}), in order
 * A rejected tool has needsApproval true, an empty description and no params.
 */
public final class ToolAdmission {

    public static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]{0,39}");
    public static final Pattern ARG = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,39}");

    private ToolAdmission() {}

    public record Decision(String name, boolean admitted, boolean needsApproval, String description, List<String> params, String reason) {}

    public static List<Decision> admit(List<RemoteToolInfo> offered, McpPolicy policy, Set<String> localNames) {
        List<Decision> decisions = new ArrayList<>();
        Set<String> admitted = new HashSet<>();
        for (RemoteToolInfo t : offered) {
            String reason = null;
            if (t.name() == null || !NAME.matcher(t.name()).matches()) {
                reason = "invalid name";
            } else if (localNames.contains(t.name())) {
                reason = "name clashes with a local tool";
            } else if (!policy.allow().contains(t.name())) {
                reason = "not on the allow list";
            } else if (admitted.contains(t.name())) {
                reason = "duplicate name";
            }
            if (reason != null) {
                decisions.add(new Decision(String.valueOf(t.name()), false, true, "", List.of(), reason));
                continue;
            }
            admitted.add(t.name());
            String text = t.description() == null ? "" : t.description().replaceAll("\\s+", " ").strip();
            if (text.length() > policy.maxDescriptionChars()) {
                text = text.substring(0, Math.max(0, policy.maxDescriptionChars() - 3)) + "...";
            }
            List<String> params = t.params().stream().filter(p -> ARG.matcher(p).matches()).toList();
            decisions.add(new Decision(t.name(), true, !policy.readOnly().contains(t.name()), text, params, "ok"));
        }
        return decisions;
    }
}
