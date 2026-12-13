package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class AgentReplyTest {

    @Test
    void readsAToolCall() {
        Action a = AgentReply.parse("{\"tool\": \"lookup_ticket\", \"args\": {\"id\": \"T-1001\"}}");

        assertThat(a).isEqualTo(new Action.CallTool("lookup_ticket", Map.of("id", "T-1001")));
    }

    @Test
    void readsAFinalAnswer() {
        assertThat(AgentReply.parse("{\"final\": \"Open a new ticket.\"}")).isEqualTo(new Action.Finish("Open a new ticket."));
    }

    @Test
    void findsTheJsonInsideACodeFenceAndAroundText() {
        Action a = AgentReply.parse("Sure! Here is my step:\n```json\n{\"final\": \"Done.\"}\n```\nHope that helps.");

        assertThat(a).isEqualTo(new Action.Finish("Done."));
    }

    @Test
    void aToolCallWithoutArgsHasEmptyArgs() {
        Action a = AgentReply.parse("{\"tool\": \"ping\"}");

        assertThat(a).isEqualTo(new Action.CallTool("ping", Map.of()));
    }

    @Test
    void numbersInArgsBecomeText() {
        Action a = AgentReply.parse("{\"tool\": \"t\", \"args\": {\"n\": 5, \"ratio\": 0.5}}");

        assertThat(a).isEqualTo(new Action.CallTool("t", Map.of("n", "5", "ratio", "0.5")));
    }

    @Test
    void textWithNoJsonIsInvalid() {
        assertThat(AgentReply.parse("I think we should check the ticket.")).isInstanceOf(Action.Invalid.class);
    }

    @Test
    void brokenJsonIsInvalid() {
        assertThat(AgentReply.parse("{\"tool\": ")).isInstanceOf(Action.Invalid.class);
        assertThat(AgentReply.parse("{\"tool\": \"x\",, }")).isInstanceOf(Action.Invalid.class);
    }

    @Test
    void anObjectWithNeitherToolNorFinalIsInvalid() {
        assertThat(AgentReply.parse("{\"answer\": \"hi\"}")).isInstanceOf(Action.Invalid.class);
    }

    @Test
    void anEmptyReplyIsInvalid() {
        assertThat(AgentReply.parse("")).isInstanceOf(Action.Invalid.class);
        assertThat(AgentReply.parse(null)).isInstanceOf(Action.Invalid.class);
    }
}
