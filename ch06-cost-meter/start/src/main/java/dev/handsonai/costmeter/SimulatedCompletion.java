package dev.handsonai.costmeter;

/** A pretend model with fixed token counts, so you can watch a budget stop without Ollama or a bill. */
public final class SimulatedCompletion implements Completion {

    private final long input;
    private final long output;

    public SimulatedCompletion(long input, long output) {
        this.input = input;
        this.output = output;
    }

    @Override
    public Result complete(String system, String user) {
        return new Result("(simulated answer)", input, output);
    }
}
