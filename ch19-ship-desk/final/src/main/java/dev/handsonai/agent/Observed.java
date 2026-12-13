package dev.handsonai.agent;

import java.util.List;

/**
 * What we saw in one run, boiled down to the things we can check without a model.
 *
 * @param route  the route the router chose
 * @param status how the run ended, as the name of the status (for example "DONE")
 * @param text   the answer, or the reason it stopped
 * @param tools  the names of the tools that were called, in order (a tool called twice shows twice)
 */
public record Observed(String route, String status, String text, List<String> tools) {}
