package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SamplerTest {

    static Trace trace(String id, String question, String status, String route, String... tools) {
        java.util.ArrayList<Span> spans = new java.util.ArrayList<>();
        spans.add(new Span(0, -1, "run", "acme", 0, 100, "ok", Map.of()));
        for (String tool : tools) {
            spans.add(new Span(spans.size(), 0, "tool", tool, 0, 1, "ok", Map.of()));
        }
        return new Trace(id, "acme", question, route, status, 0, 100, spans);
    }

    @Test
    void theHashIsTheSameOnEveryMachine() {
        assertThat(Sampler.stableHash("a")).isEqualTo(97);
        assertThat(Sampler.stableHash("ab")).isEqualTo(3105);
        assertThat(Sampler.stableHash("")).isEqualTo(0);
    }

    @Test
    void everyBadRunIsPickedEvenWhenNoGoodRunIs() {
        List<Trace> all = List.of(trace("a", "q1", "DONE", "kb"), trace("b", "q2", "FAILED", ""), trace("c", "q3", "OVER_BUDGET", "plan"));

        List<Trace> picked = Sampler.pick(all, 0);

        assertThat(picked.stream().map(Trace::id).toList()).containsExactly("b", "c");
    }

    @Test
    void aboutOneGoodRunInNIsPickedAndAlwaysTheSameOnes() {
        List<Trace> all = new java.util.ArrayList<>();
        for (int i = 0; i < 100; i++) {
            all.add(trace("run-" + i, "question " + i, "DONE", "kb"));
        }

        List<Trace> first = Sampler.pick(all, 10);
        List<Trace> second = Sampler.pick(all, 10);

        assertThat(first.size()).isGreaterThan(0);
        assertThat(first.size()).isLessThan(30);
        assertThat(first).isEqualTo(second);
    }

    @Test
    void aRunWithoutAUsableQuestionIsSkipped() {
        List<Trace> all = List.of(trace("a", "", "FAILED", ""), trace("b", "(resumed)", "FAILED", ""), trace("c", "real question", "FAILED", ""));

        assertThat(Sampler.pick(all, 1).stream().map(Trace::id).toList()).containsExactly("c");
    }

    @Test
    void aDraftFromAGoodRunKeepsTheRouteTheStatusAndTheToolsWithoutRepeats() {
        String line = Sampler.draft(trace("run-1", "What is T-1001?", "DONE", "tickets", "lookup_ticket", "ask_kb", "lookup_ticket"));

        assertThat(line).isEqualTo("{\"id\":\"sample-run-1\",\"tenant\":\"acme\",\"question\":\"What is T-1001?\",\"tags\":[\"sampled\",\"review\"],"
                + "\"route\":\"tickets\",\"status\":\"DONE\",\"tools_called\":[\"lookup_ticket\",\"ask_kb\"]}");
    }

    @Test
    void aDraftFromABadRunHasOnlyTheQuestionAndTheTags() {
        String line = Sampler.draft(trace("run-2", "What is T-1001?", "FAILED", "tickets", "lookup_ticket"));

        assertThat(line).isEqualTo("{\"id\":\"sample-run-2\",\"tenant\":\"acme\",\"question\":\"What is T-1001?\","
                + "\"tags\":[\"sampled\",\"review\",\"bad-run\"]}");
    }

    @Test
    void aDraftFromAStoppedRunAlsoHasNoExpectationBecauseAnEvaluationNeverApproves() {
        String line = Sampler.draft(trace("run-3", "Open a ticket", "STOPPED", "tickets", "create_ticket"));

        assertThat(line).doesNotContain("status");
        assertThat(line).doesNotContain("tools_called");
    }

    @Test
    void everyDraftIsAValidLineOfTheEvaluationFile() {
        List<Trace> all = List.of(trace("run-1", "What is \"T-1001\"?", "DONE", "tickets", "lookup_ticket"), trace("run-2", "q2", "FAILED", ""),
                trace("run-3", "q3", "REFUSED", "none"), trace("run-4", "q4", "STOPPED", "tickets", "create_ticket"));
        String file = String.join("\n", all.stream().map(Sampler::draft).toList());

        List<EvalCase> cases = EvalParser.parse(file);

        assertThat(cases).hasSize(4);
        assertThat(cases.get(0).toolsCalled()).containsExactly("lookup_ticket");
        assertThat(cases.get(0).question()).isEqualTo("What is \"T-1001\"?");
        assertThat(cases.get(1).status()).isNull();
        assertThat(cases.get(2).route()).isEqualTo("none");
    }
}
