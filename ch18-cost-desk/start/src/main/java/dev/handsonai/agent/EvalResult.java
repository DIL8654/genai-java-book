package dev.handsonai.agent;

import java.util.List;

/** The outcome of one case: did it pass, why not, and what we saw. */
public record EvalResult(String id, List<String> tags, boolean passed, List<String> failures, Observed observed) {}
