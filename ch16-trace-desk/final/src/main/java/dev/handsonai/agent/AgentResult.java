package dev.handsonai.agent;

import java.util.List;

/** How a run ended, and everything that happened in it. */
public record AgentResult(Status status, String text, List<StepRecord> steps) {

    public enum Status {
        /** The model gave a final answer. */
        DONE,
        /** The step limit was reached. */
        STOPPED_STEPS,
        /** The model kept repeating the same call. */
        STOPPED_REPEAT,
        /** A tool needs a person's yes. The run is saved. Use {@code resume}. */
        WAITING,
        /** The run used its budget (calls, characters or time). The run is saved. */
        STOPPED_BUDGET,
        /** The chat model failed (network, server). The run is saved, so you can resume. */
        FAILED
    }
}
