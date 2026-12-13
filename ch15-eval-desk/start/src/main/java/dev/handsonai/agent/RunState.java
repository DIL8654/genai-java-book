package dev.handsonai.agent;

import java.util.List;

/** Everything needed to continue a run later: who asked, what, and every step so far. */
public record RunState(String runId, String tenant, String question, List<StepRecord> steps) {}
