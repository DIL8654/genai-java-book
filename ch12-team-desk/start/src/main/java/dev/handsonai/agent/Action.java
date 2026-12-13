package dev.handsonai.agent;

import java.util.Map;

/** What the model asked for in one reply. Exactly one of the three. */
public sealed interface Action {

    /** "Run this tool with these arguments." */
    record CallTool(String tool, Map<String, String> args) implements Action {}

    /** "I am done. This is my answer." */
    record Finish(String text) implements Action {}

    /** The reply could not be read as an action. The loop tells the model and tries again. */
    record Invalid(String why) implements Action {}
}
