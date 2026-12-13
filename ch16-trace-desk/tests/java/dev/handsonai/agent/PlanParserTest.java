package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlanParserTest {

    @Test
    void readsAPlan() {
        PlanParser.Result r = PlanParser.parse("{\"steps\": [{\"specialist\": \"tickets\", \"task\": \"Look up T-1001.\"}, {\"specialist\": \"kb\", \"task\": \"Explain it.\"}]}");

        assertThat(r.problem()).isNull();
        assertThat(r.plan().steps()).hasSize(2);
        assertThat(r.plan().steps().get(0)).isEqualTo(new Plan.Step("tickets", "Look up T-1001."));
        assertThat(r.plan().steps().get(1).specialist()).isEqualTo("kb");
    }

    @Test
    void toleratesACodeFenceAndTextAroundTheJson() {
        PlanParser.Result r = PlanParser.parse("Here is the plan:\n```json\n{\"steps\": [{\"specialist\": \"kb\", \"task\": \"Explain.\"}]}\n```\nDone.");

        assertThat(r.plan().steps()).hasSize(1);
    }

    @Test
    void anEmptyListIsAPlanWithNoSteps() {
        assertThat(PlanParser.parse("{\"steps\": []}").plan().steps()).isEmpty();
    }

    @Test
    void missingFieldsBecomeEmptyTextSoThePlanCheckCanReportThem() {
        PlanParser.Result r = PlanParser.parse("{\"steps\": [{\"specialist\": \"kb\"}, {\"task\": \"x\"}]}");

        assertThat(r.plan().steps().get(0)).isEqualTo(new Plan.Step("kb", ""));
        assertThat(r.plan().steps().get(1)).isEqualTo(new Plan.Step("", "x"));
    }

    @Test
    void textWithoutJsonIsAProblem() {
        assertThat(PlanParser.parse("I think we should look up the ticket.").problem()).contains("no JSON object");
        assertThat(PlanParser.parse(null).problem()).contains("empty");
    }

    @Test
    void brokenJsonIsAProblem() {
        assertThat(PlanParser.parse("{\"steps\": [").problem()).isNotNull();
    }

    @Test
    void anObjectWithoutAStepsListIsAProblem() {
        assertThat(PlanParser.parse("{\"plan\": []}").problem()).contains("steps");
        assertThat(PlanParser.parse("{\"steps\": \"kb\"}").problem()).contains("steps");
    }

    @Test
    void aStepThatIsNotAnObjectIsAProblem() {
        assertThat(PlanParser.parse("{\"steps\": [\"kb\"]}").problem()).contains("not an object");
    }
}
