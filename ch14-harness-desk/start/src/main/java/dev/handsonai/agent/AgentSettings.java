package dev.handsonai.agent;

/**
 * The limits of one agent run. An agent is a loop, and a loop needs a way to stop.
 *
 * @param maxSteps           the most steps (model calls that did something) before the run is stopped
 * @param maxRepeats         the most times the same tool may be called with the same arguments
 * @param maxObservationChars a tool result longer than this is cut, so one result cannot fill the prompt
 */
public record AgentSettings(int maxSteps, int maxRepeats, int maxObservationChars) {

    public static AgentSettings defaults() {
        return new AgentSettings(6, 2, 1500);
    }
}
