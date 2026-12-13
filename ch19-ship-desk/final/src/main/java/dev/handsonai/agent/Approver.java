package dev.handsonai.agent;

import java.util.Map;

/** Asks a person whether a tool that changes something may run. */
public interface Approver {

    enum Decision {
        /** Run it now. */
        APPROVE,
        /** Do not run it. The model is told. */
        DENY,
        /** Nobody has answered yet. Save the run and stop. A person answers later with {@code resume}. */
        WAIT
    }

    Decision approve(String tool, Map<String, String> args);

    Approver ALWAYS = (tool, args) -> Decision.APPROVE;
    Approver NEVER = (tool, args) -> Decision.DENY;
    Approver LATER = (tool, args) -> Decision.WAIT;
}
