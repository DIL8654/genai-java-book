package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RouterTest {

    private static final String TEMPLATE = "Routes:\n{{routes}}\nReply with JSON.";

    private static Map<String, Specialist> team() {
        Map<String, Specialist> m = new LinkedHashMap<>();
        m.put("kb", new Specialist("kb", "Answers product questions.", new ToolBox(List.of())));
        m.put("tickets", new Specialist("tickets", "Looks up and opens tickets.", new ToolBox(List.of())));
        return m;
    }

    private static Router router(AgentLoopTest.Script chat) {
        return new Router(chat, TEMPLATE, team());
    }

    @Test
    void picksASpecialist() {
        assertThat(router(new AgentLoopTest.Script("{\"route\": \"tickets\"}")).route("Status of T-1001?")).isEqualTo("tickets");
    }

    @Test
    void picksPlanAndNone() {
        assertThat(router(new AgentLoopTest.Script("{\"route\": \"plan\"}")).route("q")).isEqualTo("plan");
        assertThat(router(new AgentLoopTest.Script("{\"route\": \"none\"}")).route("q")).isEqualTo("none");
    }

    @Test
    void ignoresCaseSpacesAndTextAroundTheJson() {
        assertThat(router(new AgentLoopTest.Script("Sure! ```{\"route\": \" KB \"}```")).route("q")).isEqualTo("kb");
    }

    @Test
    void aRouteThatDoesNotExistFallsBackToPlan() {
        assertThat(router(new AgentLoopTest.Script("{\"route\": \"billing\"}")).route("q")).isEqualTo("plan");
    }

    @Test
    void aReplyThatCannotBeReadFallsBackToPlan() {
        assertThat(router(new AgentLoopTest.Script("I would say tickets.")).route("q")).isEqualTo("plan");
        assertThat(router(new AgentLoopTest.Script("{\"route\": ")).route("q")).isEqualTo("plan");
        assertThat(router(new AgentLoopTest.Script("{\"where\": \"kb\"}")).route("q")).isEqualTo("plan");
    }

    @Test
    void theModelSeesOneLinePerSpecialistAndTheQuestion() {
        AgentLoopTest.Script chat = new AgentLoopTest.Script("{\"route\": \"kb\"}");

        router(chat).route("How do I reset SSO?");

        List<Turn> sent = chat.sent.getFirst();
        assertThat(sent).hasSize(2);
        assertThat(sent.get(0).text()).contains("- kb: Answers product questions.");
        assertThat(sent.get(0).text()).contains("- tickets: Looks up and opens tickets.");
        assertThat(sent.get(0).text()).doesNotContain("{{routes}}");
        assertThat(sent.get(1).text()).isEqualTo("How do I reset SSO?");
    }

    @Test
    void aFailingModelIsLeftToTheCaller() {
        assertThatThrownBy(() -> router(new AgentLoopTest.Script(0, "x")).route("q")).hasMessageContaining("connection refused");
    }
}
