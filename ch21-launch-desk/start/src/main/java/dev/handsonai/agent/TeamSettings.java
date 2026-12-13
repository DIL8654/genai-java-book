package dev.handsonai.agent;

/** Limits of the team, on top of the limits of each agent run. */
public record TeamSettings(int maxPlanSteps) {

    public static TeamSettings defaults() {
        return new TeamSettings(4);
    }
}
