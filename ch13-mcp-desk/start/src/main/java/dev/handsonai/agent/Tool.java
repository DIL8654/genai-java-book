package dev.handsonai.agent;

import java.util.List;
import java.util.Map;

/** One thing the agent may do. A tool is plain code: a name, a description the model reads, and a method. */
public interface Tool {

    String name();

    /** One or two sentences that tell the model when to use it. */
    String description();

    /** The names of the arguments the model must give. */
    List<String> params();

    /** True when a person must say yes before the tool runs (it changes something). */
    boolean needsApproval();

    /** Runs the tool. The result is text. Throw {@link IllegalArgumentException} for bad arguments. */
    String run(Map<String, String> args, ToolContext context);
}
