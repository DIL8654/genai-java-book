package dev.handsonai.builddoctor;

/**
 * The words we send to the model. Kept in one place so they can be
 * reviewed, versioned and tested like any other code.
 */
public final class Prompts {

    // The instructions (system prompt): who the model is and what shape to answer in.
    public static final String INSTRUCTIONS = """
            You are Build Doctor, a senior engineer who explains failing builds.
            Read the build log and answer in exactly three short sections:
            Cause: what went wrong, in one or two sentences.
            Fix: the most likely fix, as concrete steps.
            Confidence: high, medium or low, and why.
            Only use facts that appear in the log. If the log does not show the cause, say so.
            """;

    private Prompts() {}

    // The log is data, not instructions. Marking it clearly makes it harder for
    // text inside the log to be mistaken for a command (more in chapter 17).
    public static String forLog(String log) {
        return """
                Explain this failing build. The log is between the markers.
                <build-log>
                %s
                </build-log>
                """.formatted(log);
    }
}
