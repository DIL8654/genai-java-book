package dev.handsonai.agent;

import java.util.Map;

/**
 * MCP speaks JSON-RPC 2.0: one JSON object per message. Over stdio each message is ONE LINE, so a message must never
 * contain a raw new line. {@link #quote} escapes them. The builders return finished lines.
 */
public final class JsonRpc {

    private JsonRpc() {}

    /** A message that was read: a request (id and method), a notification (method only) or a response (id and result or error). */
    public record Message(String id, String method, Map<?, ?> params, Map<?, ?> result, Map<?, ?> error) {
        public boolean isRequest() { return id != null && method != null; }
        public boolean isNotification() { return id == null && method != null; }
        public boolean isResponse() { return method == null && id != null; }
    }

    public static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /** A JSON object whose values are all text, for example the arguments of a tool call. */
    public static String stringObject(Map<String, String> values) {
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(quote(e.getKey())).append(':').append(quote(e.getValue()));
        }
        return sb.append('}').toString();
    }

    public static String request(long id, String method, String paramsJson) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":" + quote(method) + ",\"params\":" + paramsJson + "}";
    }

    public static String notification(String method) {
        return "{\"jsonrpc\":\"2.0\",\"method\":" + quote(method) + "}";
    }

    /** @param idJson the id exactly as the request had it (a number or a quoted string), or "null" */
    public static String result(String idJson, String resultJson) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + idJson + ",\"result\":" + resultJson + "}";
    }

    public static String error(String idJson, int code, String message) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + idJson + ",\"error\":{\"code\":" + code + ",\"message\":" + quote(message) + "}}";
    }

    /** Reads one line. Throws IllegalArgumentException if it is not a JSON-RPC 2.0 object. */
    public static Message parse(String line) {
        Object value;
        try {
            value = MiniJson.parse(line);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("not JSON: " + e.getMessage());
        }
        if (!(value instanceof Map<?, ?> m) || !"2.0".equals(m.get("jsonrpc"))) {
            throw new IllegalArgumentException("not a JSON-RPC 2.0 message");
        }
        return new Message(idText(m.get("id")), m.get("method") instanceof String s ? s : null,
                m.get("params") instanceof Map<?, ?> p ? p : null,
                m.get("result") instanceof Map<?, ?> r ? r : null,
                m.get("error") instanceof Map<?, ?> e ? e : null);
    }

    /** The id as it must be echoed in the answer: a whole number stays a number, text stays quoted. Null if there is no id. */
    static String idText(Object id) {
        if (id instanceof Double d && d == Math.rint(d)) {
            return String.valueOf(d.longValue());
        }
        if (id instanceof Double d) {
            return String.valueOf(d);
        }
        return id instanceof String s ? quote(s) : null;
    }
}
