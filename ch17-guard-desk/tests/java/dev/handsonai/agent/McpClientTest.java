package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class McpClientTest {

    private final TicketBook book = new TicketBook(List.of(new TicketBook.Ticket("T-1001", "acme", "SSO login fails", "open")));

    private McpClient loopbackClient() {
        McpServer server = new McpServer("t", new ToolBox(List.of(Tools.lookupTicket(book), Tools.createTicket(book))), new ToolContext("acme", "mcp"));
        return new McpClient(new LoopbackTransport(server), 1000);
    }

    /** A server that answers initialize with the given result, and tools/list and tools/call with the given result. */
    private static FakeTransport scripted(String initResult, String otherResult) {
        return new FakeTransport(line -> {
            JsonRpc.Message m = JsonRpc.parse(line);
            if (m.isNotification()) {
                return List.of();
            }
            return List.of(JsonRpc.result(m.id(), m.method().equals("initialize") ? initResult : otherResult));
        });
    }

    private static final String INIT_OK = "{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{\"tools\":{}},\"serverInfo\":{\"name\":\"s\",\"version\":\"1\"}}";

    @Test
    void theHandshakeSendsInitializeAndThenTheInitializedNotification() {
        FakeTransport t = scripted(INIT_OK, "{}");

        new McpClient(t, 1000).initialize();

        assertThat(t.sent).hasSize(2);
        assertThat(FakeTransport.methodOf(t.sent.get(0))).isEqualTo("initialize");
        assertThat(t.sent.get(0)).contains("\"protocolVersion\":\"2025-06-18\"");
        assertThat(FakeTransport.methodOf(t.sent.get(1))).isEqualTo("notifications/initialized");
        assertThat(JsonRpc.parse(t.sent.get(1)).id()).isNull();
    }

    @Test
    void afterTheHandshakeAServerAcceptsToolRequests() {
        McpClient c = loopbackClient();

        c.initialize();

        assertThat(c.listTools()).hasSize(2);
    }

    @Test
    void listToolsReadsNameDescriptionAndArgumentNames() {
        McpClient c = loopbackClient();
        c.initialize();

        List<RemoteToolInfo> tools = c.listTools();

        assertThat(tools.get(0).name()).isEqualTo("lookup_ticket");
        assertThat(tools.get(0).description()).contains("support ticket");
        assertThat(tools.get(0).params()).containsExactly("id");
        assertThat(tools.get(1).name()).isEqualTo("create_ticket");
        assertThat(tools.get(1).params()).containsExactly("subject");
    }

    @Test
    void listToolsFollowsTheCursorToTheNextPage() {
        FakeTransport t = new FakeTransport(line -> {
            JsonRpc.Message m = JsonRpc.parse(line);
            if (m.isNotification()) {
                return List.of();
            }
            if (m.method().equals("initialize")) {
                return List.of(JsonRpc.result(m.id(), INIT_OK));
            }
            boolean second = m.params() != null && "p2".equals(m.params().get("cursor"));
            return List.of(JsonRpc.result(m.id(), second
                    ? "{\"tools\":[{\"name\":\"b\",\"description\":\"B\",\"inputSchema\":{}}]}"
                    : "{\"tools\":[{\"name\":\"a\",\"description\":\"A\",\"inputSchema\":{}}],\"nextCursor\":\"p2\"}"));
        });
        McpClient c = new McpClient(t, 1000);
        c.initialize();

        assertThat(c.listTools().stream().map(RemoteToolInfo::name).toList()).containsExactly("a", "b");
    }

    @Test
    void aServerThatNeverStopsPagingIsStopped() {
        FakeTransport t = scripted(INIT_OK, "{\"tools\":[],\"nextCursor\":\"again\"}");
        McpClient c = new McpClient(t, 1000);
        c.initialize();

        assertThatThrownBy(c::listTools).hasMessageContaining("more than 10 pages");
    }

    @Test
    void callToolReturnsTheTextAndTheErrorFlag() {
        McpClient c = loopbackClient();
        c.initialize();

        McpClient.CallResult ok = c.callTool("lookup_ticket", Map.of("id", "T-1001"));
        McpClient.CallResult failed = c.callTool("lookup_ticket", Map.of());

        assertThat(ok.text()).isEqualTo("T-1001: SSO login fails (status: open)");
        assertThat(ok.isError()).isFalse();
        assertThat(failed.isError()).isTrue();
        assertThat(failed.text()).contains("missing argument \"id\"");
    }

    @Test
    void contentThatIsNotTextIsLeftOut() {
        FakeTransport t = scripted(INIT_OK, "{\"content\":[{\"type\":\"text\",\"text\":\"hello\"},{\"type\":\"image\",\"data\":\"AAAA\",\"mimeType\":\"image/png\"}]}");
        McpClient c = new McpClient(t, 1000);
        c.initialize();

        assertThat(c.callTool("x", Map.of()).text()).isEqualTo("hello\n[non-text content left out]");
    }

    @Test
    void aServerThatDoesNotAnswerIsGivenUpOnAfterTheTimeout() {
        McpClient c = new McpClient(FakeTransport.silent(), 50);

        assertThatThrownBy(c::initialize).isInstanceOf(McpException.class).hasMessageContaining("no answer to initialize").hasMessageContaining("50 ms");
    }

    @Test
    void aProtocolErrorBecomesAnException() {
        FakeTransport t = new FakeTransport(line -> {
            JsonRpc.Message m = JsonRpc.parse(line);
            return m.isNotification() ? List.of() : List.of(JsonRpc.error(m.id(), -32601, "Method not found: initialize"));
        });

        assertThatThrownBy(() -> new McpClient(t, 1000).initialize()).hasMessageContaining("Method not found").hasMessageContaining("-32601");
    }

    @Test
    void aProtocolVersionWeDoNotKnowIsRefused() {
        FakeTransport t = scripted("{\"protocolVersion\":\"1999-01-01\",\"capabilities\":{\"tools\":{}}}", "{}");

        assertThatThrownBy(() -> new McpClient(t, 1000).initialize()).hasMessageContaining("protocol version we do not support").hasMessageContaining("1999-01-01");
    }

    @Test
    void aServerWithoutTheToolsCapabilityIsRefused() {
        FakeTransport t = scripted("{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{}}", "{}");

        assertThatThrownBy(() -> new McpClient(t, 1000).initialize()).hasMessageContaining("does not offer tools");
    }

    @Test
    void anOlderKnownVersionIsAccepted() {
        FakeTransport t = scripted("{\"protocolVersion\":\"2025-03-26\",\"capabilities\":{\"tools\":{}}}", "{}");

        new McpClient(t, 1000).initialize();
    }

    @Test
    void messagesForOtherThingsAreSkippedWhileWaitingForTheAnswer() {
        FakeTransport t = new FakeTransport(line -> {
            JsonRpc.Message m = JsonRpc.parse(line);
            if (m.isNotification()) {
                return List.of();
            }
            return List.of(JsonRpc.notification("notifications/message"),
                    JsonRpc.result("999", "{}"),
                    JsonRpc.result(m.id(), INIT_OK));
        });

        new McpClient(t, 1000).initialize();
    }

    @Test
    void aLineThatIsNotAMessageIsAnError() {
        FakeTransport t = new FakeTransport(line -> List.of("Server starting..."));

        assertThatThrownBy(() -> new McpClient(t, 1000).initialize()).hasMessageContaining("not a message");
    }

    @Test
    void aResponseWithNeitherResultNorErrorIsAnError() {
        FakeTransport t = new FakeTransport(line -> List.of("{\"jsonrpc\":\"2.0\",\"id\":1}"));

        assertThatThrownBy(() -> new McpClient(t, 1000).initialize()).hasMessageContaining("neither a result nor an error");
    }
}
