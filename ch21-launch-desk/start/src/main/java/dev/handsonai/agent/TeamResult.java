package dev.handsonai.agent;

import java.util.List;

/**
 * How a team run ended.
 *
 * @param route    what the router chose: a specialist name, "plan" or "none"
 * @param plan     the plan, when the route was "plan", otherwise null
 * @param outcomes what each specialist did, in order
 */
public record TeamResult(Status status, String text, String route, Plan plan, List<Outcome> outcomes) {

    public enum Status {
        /** There is a final answer. */
        DONE,
        /** The router said the message is not about our product or tickets. */
        REFUSED,
        /** The planner could not make an acceptable plan, even after one correction. */
        BAD_PLAN,
        /** A specialist did not finish (a limit, or it waits for approval). The team stopped. */
        STOPPED,
        /** The run used its budget before it could finish. */
        OVER_BUDGET,
        /** The chat model could not be reached. */
        FAILED
    }

    /** One specialist's work: what it was asked, how the run ended, and its saved run id. */
    public record Outcome(String specialist, String task, String runId, AgentResult result) {}
}
