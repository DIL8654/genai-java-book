package dev.handsonai.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A tool that lives in another process, shown to the agent as an ordinary {@link Tool}. The agent loop does not know
 * the difference. Name, description, argument names and the need for approval all come from OUR decision
 * ({@link ToolAdmission}), not from the server. Only arguments that the decision lists are sent on.
 */
public final class RemoteTool implements Tool {

    private final McpClient client;
    private final ToolAdmission.Decision decision;

    public RemoteTool(McpClient client, ToolAdmission.Decision decision) {
        this.client = client;
        this.decision = decision;
    }

    @Override
    public String name() {
        return decision.name();
    }

    @Override
    public String description() {
        return decision.description();
    }

    @Override
    public List<String> params() {
        return decision.params();
    }

    @Override
    public boolean needsApproval() {
        return decision.needsApproval();
    }

    /** The context is not sent: the server was started for one tenant, and the identity belongs to the connection. */
    @Override
    public String run(Map<String, String> args, ToolContext context) {
        Map<String, String> sent = new LinkedHashMap<>();
        for (String p : decision.params()) {
            if (args.containsKey(p)) {
                sent.put(p, args.get(p));
            }
        }
        McpClient.CallResult r = client.callTool(decision.name(), sent);
        return r.isError() ? "Tool error: " + r.text() : r.text();
    }
}
