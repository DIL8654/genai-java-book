package dev.handsonai.agent;

import java.util.List;

/**
 * What a team needs to carry on with a plan after it stopped: the question, the plan, and the text each finished step gave.
 * The next step to run is the one after the finished ones. Each step's own run is saved as before, by its run id.
 */
public record TeamState(String runId, String tenant, String question, List<Plan.Step> steps, List<String> results) {}
