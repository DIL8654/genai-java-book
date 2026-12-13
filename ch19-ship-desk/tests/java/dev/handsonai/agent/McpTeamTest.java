package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The team of chapter 12, with the ticket tools coming from an MCP server instead of from the program. */
class McpTeamTest {

    private static final String ROUTE_TICKETS = "{\"route\": \"tickets\"}";
    private static final String LOOKUP = "{\"tool\": \"lookup_ticket\", \"args\": {\"id\": \"T-1001\"}}";
    private static final String CREATE = "{\"tool\": \"create_ticket\", \"args\": {\"subject\": \"SSO login fails\"}}";
    private static final Prompts PROMPTS = new Prompts("Route.\n{{routes}}", "Plan.\n{{specialists}} {{max}}", "Write.", "You are {{name}}. {{role}}\n{{tools}}");

    private final TicketBook book = new TicketBook(List.of(new TicketBook.Ticket("T-1001", "acme", "SSO login fails with error SSO-102", "open")));

    private Team team(Chat chat, Approver approver) {
        McpClient client = new McpClient(new LoopbackTransport(new McpServer("fjordline-tickets",
                new ToolBox(List.of(Tools.lookupTicket(book), Tools.createTicket(book))), new ToolContext("acme", "mcp"))), 1000);
        McpTools.Connected c = McpTools.connect(client, McpPolicy.of("lookup_ticket,create_ticket", "lookup_ticket", 300), Set.of("ask_kb"));
        Tool kb = new Tool() {
            public String name() { return "ask_kb"; }
            public String description() { return "Answers product questions."; }
            public List<String> params() { return List.of("question"); }
            public boolean needsApproval() { return false; }
            public String run(Map<String, String> args, ToolContext ctx) { return "unused"; }
        };
        Specialist tickets = new Specialist("tickets", "Looks up and opens tickets.", new ToolBox(c.tools()));
        Specialist kbSpecialist = new Specialist("kb", "Answers product questions.", new ToolBox(List.of(kb)));
        return new Team(chat, List.of(kbSpecialist, tickets), approver, new Checkpoints.InMemory(), new AgentSettings(6, 2, 1500), TeamSettings.defaults(), PROMPTS);
    }

    @Test
    void aSpecialistAnswersWithADataFromTheMcpServer() {
        AgentLoopTest.Script chat = new AgentLoopTest.Script(ROUTE_TICKETS, LOOKUP, "{\"final\": \"T-1001 is open.\"}");

        TeamResult r = team(chat, Approver.ALWAYS).answer("acme", "r1", "Status of T-1001?");

        assertThat(r.status()).isEqualTo(TeamResult.Status.DONE);
        StepRecord step = r.outcomes().get(0).result().steps().get(0);
        assertThat(step.kind()).isEqualTo("tool");
        assertThat(step.observation()).isEqualTo("T-1001: SSO login fails with error SSO-102 (status: open)");
    }

    @Test
    void theSpecialistSeesTheRemoteToolsAndTheApprovalFlagInItsInstructions() {
        AgentLoopTest.Script chat = new AgentLoopTest.Script(ROUTE_TICKETS, "{\"final\": \"ok\"}");

        team(chat, Approver.ALWAYS).answer("acme", "r1", "Hello");

        String system = chat.sent.get(1).get(0).text();
        assertThat(system).contains("- lookup_ticket(id):").contains("- create_ticket(subject):").contains("A person must approve it first.");
        assertThat(system).doesNotContain("ask_kb");
    }

    @Test
    void aChangeOnTheServerStillWaitsForAPersonAndNothingReachesTheServerBeforeThat() {
        AgentLoopTest.Script chat = new AgentLoopTest.Script(ROUTE_TICKETS, CREATE);

        TeamResult r = team(chat, Approver.LATER).answer("acme", "r1", "Open a ticket");

        assertThat(r.status()).isEqualTo(TeamResult.Status.STOPPED);
        assertThat(r.text()).contains("WAITING");
        assertThat(book.count("acme")).isEqualTo(1);
    }

    @Test
    void anApprovedChangeIsMadeOnTheServer() {
        AgentLoopTest.Script chat = new AgentLoopTest.Script(ROUTE_TICKETS, CREATE, "{\"final\": \"Opened.\"}");

        TeamResult r = team(chat, Approver.ALWAYS).answer("acme", "r1", "Open a ticket");

        assertThat(r.status()).isEqualTo(TeamResult.Status.DONE);
        assertThat(book.count("acme")).isEqualTo(2);
        assertThat(r.outcomes().get(0).result().steps().get(0).observation()).startsWith("Created T-5000");
    }

    @Test
    void aDeniedChangeNeverReachesTheServer() {
        AgentLoopTest.Script chat = new AgentLoopTest.Script(ROUTE_TICKETS, CREATE, "{\"final\": \"A person did not approve it.\"}");

        team(chat, Approver.NEVER).answer("acme", "r1", "Open a ticket");

        assertThat(book.count("acme")).isEqualTo(1);
    }
}
