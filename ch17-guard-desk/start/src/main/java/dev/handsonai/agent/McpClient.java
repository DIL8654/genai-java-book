package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The client side of MCP, as much as this chapter needs: the handshake, tools/list and tools/call.
 * Every wait has a timeout. Every answer is checked before it is used. Nothing here trusts the server.
 */
public final class McpClient implements AutoCloseable {

    public static final String PROTOCOL_VERSION = "2025-06-18";
    private static final Set<String> SUPPORTED = Set.of("2025-06-18", "2025-03-26");
    private static final int MAX_PAGES = 10;

    /** What a tool call gave back: the text, and whether the server says it failed (a tool error, not a protocol error). */
    public record CallResult(String text, boolean isError) {}

    private final McpTransport transport;
    private final long timeoutMillis;
    private long nextId = 0;

    public McpClient(McpTransport transport, long timeoutMillis) {
        this.transport = transport;
        this.timeoutMillis = timeoutMillis;
    }

    /** initialize, then the notification "initialized". Checks that the server speaks a version we know. */
    public void initialize() {
        Map<?, ?> result = call("initialize", "{\"protocolVersion\":" + JsonRpc.quote(PROTOCOL_VERSION)
                + ",\"capabilities\":{},\"clientInfo\":{\"name\":\"helpdesk-copilot\",\"version\":\"1.0.0\"}}");
        Object version = result.get("protocolVersion");
        if (!(version instanceof String v) || !SUPPORTED.contains(v)) {
            throw new McpException("the MCP server uses a protocol version we do not support: " + version);
        }
        if (!(result.get("capabilities") instanceof Map<?, ?> caps) || !caps.containsKey("tools")) {
            throw new McpException("the MCP server does not offer tools");
        }
        transport.send(JsonRpc.notification("notifications/initialized"));
    }

    public List<RemoteToolInfo> listTools() {
        List<RemoteToolInfo> tools = new ArrayList<>();
        String cursor = null;
        for (int page = 0; page < MAX_PAGES; page++) {
            Map<?, ?> result = call("tools/list", cursor == null ? "{}" : "{\"cursor\":" + JsonRpc.quote(cursor) + "}");
            if (!(result.get("tools") instanceof List<?> list)) {
                throw new McpException("tools/list gave no list of tools");
            }
            for (Object o : list) {
                if (o instanceof Map<?, ?> t && t.get("name") instanceof String name) {
                    String description = t.get("description") instanceof String d ? d : "";
                    tools.add(new RemoteToolInfo(name, description, paramNames(t.get("inputSchema"))));
                }
            }
            if (!(result.get("nextCursor") instanceof String next) || next.isEmpty()) {
                return tools;
            }
            cursor = next;
        }
        throw new McpException("tools/list has more than " + MAX_PAGES + " pages");
    }

    public CallResult callTool(String name, Map<String, String> args) {
        Map<?, ?> result = call("tools/call", "{\"name\":" + JsonRpc.quote(name) + ",\"arguments\":" + JsonRpc.stringObject(args) + "}");
        boolean isError = Boolean.TRUE.equals(result.get("isError"));
        StringBuilder text = new StringBuilder();
        if (result.get("content") instanceof List<?> content) {
            for (Object o : content) {
                if (!text.isEmpty()) {
                    text.append('\n');
                }
                if (o instanceof Map<?, ?> item && "text".equals(item.get("type")) && item.get("text") instanceof String s) {
                    text.append(s);
                } else {
                    text.append("[non-text content left out]");
                }
            }
        }
        return new CallResult(text.toString(), isError);
    }

    @Override
    public void close() {
        transport.close();
    }

    private static List<String> paramNames(Object schema) {
        List<String> names = new ArrayList<>();
        if (schema instanceof Map<?, ?> s && s.get("properties") instanceof Map<?, ?> props) {
            for (Object k : props.keySet()) {
                names.add(String.valueOf(k));
            }
        }
        return names;
    }

    /** Sends a request and waits for the answer with the same id. Lines for other things are skipped. */
    private Map<?, ?> call(String method, String paramsJson) {
        long id = ++nextId;
        transport.send(JsonRpc.request(id, method, paramsJson));
        long deadline = System.nanoTime() + timeoutMillis * 1_000_000L;
        while (true) {
            long left = (deadline - System.nanoTime()) / 1_000_000L;
            String line = left <= 0 ? null : transport.receive(left);
            if (line == null) {
                throw new McpException("no answer to " + method + " from the MCP server within " + timeoutMillis + " ms");
            }
            JsonRpc.Message m;
            try {
                m = JsonRpc.parse(line);
            } catch (IllegalArgumentException e) {
                throw new McpException("the MCP server sent something that is not a message: " + e.getMessage());
            }
            if (!m.isResponse() || !String.valueOf(id).equals(m.id())) {
                continue;
            }
            if (m.error() != null) {
                throw new McpException(method + " failed: " + m.error().get("message") + " (code " + m.error().get("code") + ")");
            }
            if (m.result() == null) {
                throw new McpException(method + " gave neither a result nor an error");
            }
            return new LinkedHashMap<>(m.result());
        }
    }
}
