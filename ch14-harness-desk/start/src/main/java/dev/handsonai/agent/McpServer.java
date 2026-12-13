package dev.handsonai.agent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintStream;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A minimal MCP server for the tools of a {@link ToolBox}. It answers initialize, ping, tools/list and tools/call.
 *
 * WHO IS ASKING is decided when the server starts: the {@link ToolContext} (tenant) is given to the constructor. A tool
 * call can carry arguments, but never an identity. That is how a server process stays tied to one customer.
 */
public final class McpServer {

    private final String name;
    private final ToolBox tools;
    private final ToolContext context;
    private boolean initialized = false;

    public McpServer(String name, ToolBox tools, ToolContext context) {
        this.name = name;
        this.tools = tools;
        this.context = context;
    }

    /** Reads lines until the input ends and writes the answers. Only messages go to {@code out}; logs belong on stderr. */
    public void serve(BufferedReader in, PrintStream out) throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            String answer = handle(line);
            if (answer != null) {
                out.println(answer);
                out.flush();
            }
        }
    }

    /** One line in, one line out. Returns null when no answer is due (a notification). */
    public String handle(String line) {
        JsonRpc.Message m;
        try {
            m = JsonRpc.parse(line);
        } catch (IllegalArgumentException e) {
            return JsonRpc.error("null", -32700, "Parse error: " + e.getMessage());
        }
        if (m.id() == null) {
            if ("notifications/initialized".equals(m.method())) {
                initialized = true;
            }
            return null;
        }
        if (m.method() == null) {
            return null;
        }
        return switch (m.method()) {
            case "initialize" -> JsonRpc.result(m.id(), "{\"protocolVersion\":" + JsonRpc.quote(McpClient.PROTOCOL_VERSION)
                    + ",\"capabilities\":{\"tools\":{}},\"serverInfo\":{\"name\":" + JsonRpc.quote(name) + ",\"version\":\"1.0.0\"}}");
            case "ping" -> JsonRpc.result(m.id(), "{}");
            case "tools/list" -> initialized ? JsonRpc.result(m.id(), "{\"tools\":" + toolList() + "}") : notReady(m.id());
            case "tools/call" -> initialized ? call(m) : notReady(m.id());
            default -> JsonRpc.error(m.id(), -32601, "Method not found: " + m.method());
        };
    }

    private static String notReady(String id) {
        return JsonRpc.error(id, -32600, "The server is not initialized");
    }

    private String toolList() {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (String n : tools.names()) {
            Tool t = tools.find(n);
            if (!first) {
                sb.append(',');
            }
            first = false;
            StringBuilder props = new StringBuilder();
            StringBuilder required = new StringBuilder();
            for (String p : t.params()) {
                if (!props.isEmpty()) {
                    props.append(',');
                    required.append(',');
                }
                props.append(JsonRpc.quote(p)).append(":{\"type\":\"string\"}");
                required.append(JsonRpc.quote(p));
            }
            sb.append("{\"name\":").append(JsonRpc.quote(t.name()))
                    .append(",\"description\":").append(JsonRpc.quote(t.description()))
                    .append(",\"inputSchema\":{\"type\":\"object\",\"properties\":{").append(props)
                    .append("},\"required\":[").append(required).append("]}")
                    .append(",\"annotations\":{\"readOnlyHint\":").append(!t.needsApproval()).append("}}");
        }
        return sb.append(']').toString();
    }

    private String call(JsonRpc.Message m) {
        if (m.params() == null || !(m.params().get("name") instanceof String toolName)) {
            return JsonRpc.error(m.id(), -32602, "tools/call needs a tool name");
        }
        Tool tool = tools.find(toolName);
        if (tool == null) {
            return JsonRpc.error(m.id(), -32602, "Unknown tool: " + toolName);
        }
        Map<String, String> args = new LinkedHashMap<>();
        if (m.params().get("arguments") instanceof Map<?, ?> given) {
            for (Map.Entry<?, ?> e : given.entrySet()) {
                Object v = e.getValue();
                args.put(String.valueOf(e.getKey()), v instanceof Double d && d == Math.rint(d) ? String.valueOf(d.longValue()) : String.valueOf(v));
            }
        }
        try {
            String text = tool.run(args, context);
            return JsonRpc.result(m.id(), "{\"content\":[{\"type\":\"text\",\"text\":" + JsonRpc.quote(text) + "}],\"isError\":false}");
        } catch (RuntimeException e) {
            return JsonRpc.result(m.id(), "{\"content\":[{\"type\":\"text\",\"text\":" + JsonRpc.quote(String.valueOf(e.getMessage()))
                    + "}],\"isError\":true}");
        }
    }
}
