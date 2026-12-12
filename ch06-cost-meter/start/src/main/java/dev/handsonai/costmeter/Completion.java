package dev.handsonai.costmeter;

/**
 * The one thing Cost Meter needs from a model: text in, text out, and the token counts the provider reported.
 * The counts are null when the provider did not report them.
 */
public interface Completion {

    Result complete(String system, String user);

    record Result(String text, Long inputTokens, Long outputTokens) {}
}
