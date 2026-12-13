package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Connects to a server and turns the tools we admit into tools of the agent. */
public final class McpTools {

    private McpTools() {}

    /** @param tools the admitted tools; @param decisions what we decided for every tool the server offered, admitted or not */
    public record Connected(List<Tool> tools, List<ToolAdmission.Decision> decisions) {}

    public static Connected connect(McpClient client, McpPolicy policy, Set<String> localNames) {
        client.initialize();
        List<ToolAdmission.Decision> decisions = ToolAdmission.admit(client.listTools(), policy, localNames);
        List<Tool> tools = new ArrayList<>();
        for (ToolAdmission.Decision d : decisions) {
            if (d.admitted()) {
                tools.add(new RemoteTool(client, d));
            }
        }
        return new Connected(List.copyOf(tools), List.copyOf(decisions));
    }
}
