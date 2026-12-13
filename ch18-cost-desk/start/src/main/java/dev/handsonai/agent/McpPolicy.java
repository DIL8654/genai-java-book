package dev.handsonai.agent;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * What THIS program decides about tools that come from a server it does not control.
 *
 * @param allow               the only tool names we accept. Everything else the server offers is ignored.
 * @param readOnly            the accepted tools that we have checked and know only read. Every other accepted tool needs approval.
 *                            The server's own "read only" hint is not used: a server can say anything.
 * @param maxDescriptionChars descriptions go into the prompt, so they are cut to this length
 */
public record McpPolicy(Set<String> allow, Set<String> readOnly, int maxDescriptionChars) {

    /** From two comma separated lists, as in the settings. */
    public static McpPolicy of(String allowCsv, String readOnlyCsv, int maxDescriptionChars) {
        return new McpPolicy(csv(allowCsv), csv(readOnlyCsv), maxDescriptionChars);
    }

    private static Set<String> csv(String text) {
        Set<String> set = new LinkedHashSet<>();
        Arrays.stream(text.split(",")).map(String::strip).filter(s -> !s.isEmpty()).forEach(set::add);
        return set;
    }
}
