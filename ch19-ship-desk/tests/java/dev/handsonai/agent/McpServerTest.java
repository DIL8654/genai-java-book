package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class McpServerTest {

    private final TicketBook book = new TicketBook(List.of(
            new TicketBook.Ticket("T-1001", "acme", "SSO login fails with error SSO-102", "open"),
            new TicketBook.Ticket("T-2001", "globex", "Domain not verified", "open")));

    private McpServer server() {
        return new McpServer("test-tickets", new ToolBox(List.of(Tools.lookupTicket(book), Tools.createTicket(book))), new ToolContext("acme", "mcp"));
    }

    private static McpServer ready(McpServer s) {
        s.handle(JsonRpc.request(1, "initialize", "{}"));
        s.handle(JsonRpc.notification("notifications/initialized"));
        return s;
    }

    private static JsonRpc.Message reply(String line) {
        return JsonRpc.parse(line);
    }

    private static String call(McpServer s, String name, String argsJson) {
        return s.handle(JsonRpc.request(9, "tools/call", "{\"name\":" + JsonRpc.quote(name) + ",\"arguments\":" + argsJson + "}"));
    }

    @Test
    void initializeAnswersWithTheVersionTheToolsCapabilityAndTheServerName() {
        JsonRpc.Message r = reply(server().handle(JsonRpc.request(1, "initialize", "{}")));

        assertThat(r.result().get("protocolVersion")).isEqualTo(McpClient.PROTOCOL_VERSION);
        assertThat(((Map<?, ?>) r.result().get("capabilities")).containsKey("tools")).isTrue();
        assertThat(((Map<?, ?>) r.result().get("serverInfo")).get("name")).isEqualTo("test-tickets");
    }

    @Test
    void toolsAreRefusedUntilTheClientHasSaidInitialized() {
        McpServer s = server();
        s.handle(JsonRpc.request(1, "initialize", "{}"));

        JsonRpc.Message r = reply(s.handle(JsonRpc.request(2, "tools/list", "{}")));

        assertThat(r.error().get("message")).isEqualTo("The server is not initialized");
        assertThat(reply(call(s, "lookup_ticket", "{\"id\":\"T-1001\"}")).error()).isNotNull();
    }

    @Test
    void toolsListHasNameDescriptionSchemaAndHint() {
        JsonRpc.Message r = reply(ready(server()).handle(JsonRpc.request(2, "tools/list", "{}")));

        List<?> tools = (List<?>) r.result().get("tools");
        assertThat(tools).hasSize(2);
        Map<?, ?> first = (Map<?, ?>) tools.get(0);
        assertThat(first.get("name")).isEqualTo("lookup_ticket");
        assertThat((String) first.get("description")).contains("support ticket");
        Map<?, ?> schema = (Map<?, ?>) first.get("inputSchema");
        assertThat(schema.get("type")).isEqualTo("object");
        assertThat(((Map<?, ?>) schema.get("properties")).containsKey("id")).isTrue();
        assertThat(((Map<?, ?>) first.get("annotations")).get("readOnlyHint")).isEqualTo(true);
        assertThat(((Map<?, ?>) ((Map<?, ?>) tools.get(1)).get("annotations")).get("readOnlyHint")).isEqualTo(false);
    }

    @Test
    void aToolCallReturnsTextContent() {
        JsonRpc.Message r = reply(call(ready(server()), "lookup_ticket", "{\"id\":\"T-1001\"}"));

        assertThat(r.result().get("isError")).isEqualTo(false);
        Map<?, ?> item = (Map<?, ?>) ((List<?>) r.result().get("content")).get(0);
        assertThat(item.get("type")).isEqualTo("text");
        assertThat(item.get("text")).isEqualTo("T-1001: SSO login fails with error SSO-102 (status: open)");
    }

    @Test
    void theTenantIsFixedByTheServerAndNotByTheArguments() {
        JsonRpc.Message r = reply(call(ready(server()), "lookup_ticket", "{\"id\":\"T-2001\",\"tenant\":\"globex\"}"));

        Map<?, ?> item = (Map<?, ?>) ((List<?>) r.result().get("content")).get(0);
        assertThat(item.get("text")).isEqualTo("No ticket T-2001 for this customer.");
    }

    @Test
    void anUnknownToolIsAProtocolError() {
        JsonRpc.Message r = reply(call(ready(server()), "delete_all", "{}"));

        assertThat(r.error().get("code")).isEqualTo(-32602.0);
        assertThat(r.error().get("message")).isEqualTo("Unknown tool: delete_all");
    }

    @Test
    void aCallWithoutAToolNameIsAProtocolError() {
        JsonRpc.Message r = reply(ready(server()).handle(JsonRpc.request(5, "tools/call", "{}")));

        assertThat(r.error().get("code")).isEqualTo(-32602.0);
    }

    @Test
    void aToolThatFailsIsAToolErrorInTheResultNotAProtocolError() {
        JsonRpc.Message r = reply(call(ready(server()), "lookup_ticket", "{}"));

        assertThat(r.error()).isNull();
        assertThat(r.result().get("isError")).isEqualTo(true);
        Map<?, ?> item = (Map<?, ?>) ((List<?>) r.result().get("content")).get(0);
        assertThat((String) item.get("text")).contains("missing argument \"id\"");
    }

    @Test
    void aNumberInTheArgumentsBecomesWholeText() {
        Tool echo = new Tool() {
            public String name() { return "echo"; }
            public String description() { return "Echoes n."; }
            public List<String> params() { return List.of("n"); }
            public boolean needsApproval() { return false; }
            public String run(Map<String, String> args, ToolContext ctx) { return "n=" + args.get("n"); }
        };
        McpServer s = ready(new McpServer("e", new ToolBox(List.of(echo)), new ToolContext("acme", "mcp")));

        Map<?, ?> item = (Map<?, ?>) ((List<?>) reply(call(s, "echo", "{\"n\":5}")).result().get("content")).get(0);

        assertThat(item.get("text")).isEqualTo("n=5");
    }

    @Test
    void anUnknownMethodIsMethodNotFound() {
        JsonRpc.Message r = reply(server().handle(JsonRpc.request(3, "resources/list", "{}")));

        assertThat(r.error().get("code")).isEqualTo(-32601.0);
    }

    @Test
    void textThatIsNotJsonIsAParseErrorWithANullId() {
        String line = server().handle("hello");

        assertThat(line).contains("\"id\":null").contains("-32700");
    }

    @Test
    void aNotificationGetsNoAnswer() {
        assertThat(server().handle(JsonRpc.notification("notifications/initialized"))).isNull();
        assertThat(server().handle(JsonRpc.notification("notifications/cancelled"))).isNull();
    }

    @Test
    void theIdIsEchoedAsItWasSent() {
        assertThat(server().handle("{\"jsonrpc\":\"2.0\",\"id\":\"abc\",\"method\":\"ping\"}")).contains("\"id\":\"abc\"");
        assertThat(server().handle("{\"jsonrpc\":\"2.0\",\"id\":42,\"method\":\"ping\"}")).contains("\"id\":42,");
    }

    @Test
    void anAnswerIsOneLineEvenIfTheResultTextHasNewLines() {
        Tool multi = new Tool() {
            public String name() { return "multi"; }
            public String description() { return "Two lines."; }
            public List<String> params() { return List.of(); }
            public boolean needsApproval() { return false; }
            public String run(Map<String, String> args, ToolContext ctx) { return "one\ntwo"; }
        };
        McpServer s = ready(new McpServer("m", new ToolBox(List.of(multi)), new ToolContext("acme", "mcp")));

        String line = call(s, "multi", "{}");

        assertThat(line).doesNotContain("\n");
        Map<?, ?> item = (Map<?, ?>) ((List<?>) reply(line).result().get("content")).get(0);
        assertThat(item.get("text")).isEqualTo("one\ntwo");
    }

    @Test
    void serveAnswersEveryLineAndSkipsBlankLines() throws Exception {
        String input = JsonRpc.request(1, "initialize", "{}") + "\n\n" + JsonRpc.notification("notifications/initialized") + "\n"
                + JsonRpc.request(2, "tools/list", "{}") + "\n";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        server().serve(new BufferedReader(new StringReader(input)), new PrintStream(bytes, true, StandardCharsets.UTF_8));

        String[] lines = bytes.toString(StandardCharsets.UTF_8).strip().split("\n");
        assertThat(lines).hasSize(2);
        assertThat(lines[0]).contains("protocolVersion");
        assertThat(lines[1]).contains("lookup_ticket");
    }
}
