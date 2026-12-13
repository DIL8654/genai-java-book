package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** These tests start a real child process, the way the program does. They need no network and no database. */
class StdioServerTest {

    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    private static final String CLASSPATH = System.getProperty("java.class.path");
    private static final Path SAMPLES = Path.of("..", "samples").toAbsolutePath().normalize();

    private static McpClient ticketServer(String tenant) {
        return new McpClient(new StdioTransport(List.of(JAVA, "-cp", CLASSPATH, "dev.handsonai.agent.TicketServerMain", SAMPLES.toString(), tenant)), 15_000);
    }

    @Test
    void aRealServerProcessAnswersTheHandshakeAndTheToolList() {
        try (McpClient c = ticketServer("acme")) {
            c.initialize();

            assertThat(c.listTools().stream().map(RemoteToolInfo::name).toList()).containsExactly("lookup_ticket", "create_ticket");
        }
    }

    @Test
    void aRealServerIsTiedToTheTenantItWasStartedFor() {
        try (McpClient c = ticketServer("acme")) {
            McpTools.Connected tools = McpTools.connect(c, McpPolicy.of("lookup_ticket,create_ticket", "lookup_ticket", 300), Set.of());
            Tool lookup = new ToolBox(tools.tools()).find("lookup_ticket");

            assertThat(lookup.run(Map.of("id", "T-1001"), new ToolContext("acme", "r"))).contains("SSO login fails");
            assertThat(lookup.run(Map.of("id", "T-2001"), new ToolContext("acme", "r"))).isEqualTo("No ticket T-2001 for this customer.");
        }
        try (McpClient c = ticketServer("globex")) {
            McpTools.Connected tools = McpTools.connect(c, McpPolicy.of("lookup_ticket", "lookup_ticket", 300), Set.of());

            assertThat(new ToolBox(tools.tools()).find("lookup_ticket").run(Map.of("id", "T-2001"), new ToolContext("globex", "r"))).contains("not verified");
        }
    }

    @Test
    void aProcessThatEndsInsteadOfAnsweringIsReported() {
        McpClient c = new McpClient(new StdioTransport(List.of(JAVA, "-version")), 15_000);

        assertThatThrownBy(c::initialize).isInstanceOf(McpException.class).hasMessageContaining("process ended");
        c.close();
    }

    @Test
    void aCommandThatCannotBeStartedIsReported() {
        assertThatThrownBy(() -> new StdioTransport(List.of("/no/such/program-xyz"))).isInstanceOf(McpException.class).hasMessageContaining("could not start");
    }
}
