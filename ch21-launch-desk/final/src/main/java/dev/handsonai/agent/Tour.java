package dev.handsonai.agent;

import java.util.List;

/**
 * The command {@code tour}: the whole product on one page. For each chapter it names the command to try and what it needs,
 * so a new reader knows where to start. The text is fixed; a test checks that the commands it names are in the usage line.
 */
public final class Tour {

    private Tour() {}

    /** One row: chapter, command, what it needs ("nothing", "database", "model", "both"), what it shows. */
    public record Stop(int chapter, String command, String needs, String shows) {}

    public static final List<Stop> STOPS = List.of(
            new Stop(7, "chunks", "nothing", "a document cut into pieces"),
            new Stop(8, "search", "database", "the pieces closest to a question"),
            new Stop(10, "ask", "both", "a grounded answer with sources"),
            new Stop(11, "agent", "both", "an agent that uses tools"),
            new Stop(12, "team", "both", "a team of specialists with a plan"),
            new Stop(13, "mcp-tools", "both", "tools offered over a protocol"),
            new Stop(15, "eval", "both", "a score for the whole system"),
            new Stop(16, "health", "nothing", "traces, usage and health"),
            new Stop(17, "guard-report", "nothing", "what the guard stopped"),
            new Stop(18, "cost-report", "nothing", "what the cache and cascade saved"),
            new Stop(19, "release-check", "nothing", "go or no-go for a new version"),
            new Stop(20, "tenant-bill", "nothing", "who used what in a day"),
            new Stop(21, "launch-check", "nothing", "the production checklist"));

    public static String render() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-4s %-15s %-9s %s%n", "ch", "command", "needs", "shows"));
        for (Stop s : STOPS) {
            sb.append(String.format("%-4d %-15s %-9s %s%n", s.chapter(), s.command(), s.needs(), s.shows()).replace("\r", ""));
        }
        return sb.toString();
    }
}
