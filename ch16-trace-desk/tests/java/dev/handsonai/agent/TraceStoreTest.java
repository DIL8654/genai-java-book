package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TraceStoreTest {

    static Trace trace(String id, String status) {
        return new Trace(id, "acme", "What is T-1001?", "tickets", status, 1_797_000_000_000L, 1_797_000_004_210L, List.of(
                new Span(0, -1, "run", "acme", 1_797_000_000_000L, 1_797_000_004_210L, "ok", Map.of()),
                new Span(1, 0, "model", "chat", 1_797_000_000_010L, 1_797_000_000_830L, "ok", Map.of("tokens_in", "250", "tokens_out", "40")),
                new Span(2, 0, "tool", "lookup_ticket", 1_797_000_000_900L, 1_797_000_000_903L, "error",
                        Map.of("args", "id=T-1001", "error", "IllegalArgumentException: say \"why\"\nplease"))));
    }

    @Test
    void aTraceSurvivesTheRoundTripThroughJson() {
        Trace t = trace("run-1", "DONE");

        assertThat(TraceStore.fromJson(TraceStore.toJson(t))).isEqualTo(t);
    }

    @Test
    void aTraceIsOneLineEvenWhenATextHasQuotesAndNewLines() {
        assertThat(TraceStore.toJson(trace("run-1", "DONE")).contains("\n")).isFalse();
    }

    @Test
    void appendAddsOneLinePerTraceAndReadAllReadsThemInOrder() throws Exception {
        Path file = Files.createTempDirectory("traces").resolve("nested").resolve("traces.jsonl");

        TraceStore.append(file, trace("run-1", "DONE"));
        TraceStore.append(file, trace("run-2", "FAILED"));

        List<Trace> all = TraceStore.readAll(file);
        assertThat(all).hasSize(2);
        assertThat(all.get(0).id()).isEqualTo("run-1");
        assertThat(all.get(1).status()).isEqualTo("FAILED");
        assertThat(Files.readAllLines(file)).hasSize(2);
    }

    @Test
    void aFileThatDoesNotExistHasNoTraces() throws Exception {
        assertThat(TraceStore.readAll(Files.createTempDirectory("traces").resolve("none.jsonl"))).isEmpty();
    }

    @Test
    void aBrokenLineIsReportedWithItsNumber() throws Exception {
        Path file = Files.createTempDirectory("traces").resolve("traces.jsonl");
        Files.writeString(file, TraceStore.toJson(trace("run-1", "DONE")) + "\n\nthis is not json\n");

        assertThatThrownBy(() -> TraceStore.readAll(file)).hasMessageContaining("line 3");
    }

    @Test
    void findReturnsTheNewestForLast() {
        List<Trace> all = List.of(trace("run-1", "DONE"), trace("run-2", "DONE"));

        assertThat(TraceStore.find(all, "last").id()).isEqualTo("run-2");
    }

    @Test
    void findTakesAnExactIdOrTheNewestRunThatStartsWithTheText() {
        List<Trace> all = List.of(trace("eval-kb-1", "DONE"), trace("eval-kb-2", "DONE"), trace("run-9", "DONE"));

        assertThat(TraceStore.find(all, "run-9").id()).isEqualTo("run-9");
        assertThat(TraceStore.find(all, "eval-kb").id()).isEqualTo("eval-kb-2");
    }

    @Test
    void aWrongIdIsOneClearMessageThatListsTheNewestIds() {
        List<Trace> all = List.of(trace("run-1", "DONE"), trace("run-2", "DONE"));

        assertThatThrownBy(() -> TraceStore.find(all, "RUN-1")).hasMessageContaining("no trace with id RUN-1")
                .hasMessageContaining("run-1, run-2");
    }

    @Test
    void whenThereAreNoTracesTheMessageSaysToRunTheTeamFirst() {
        assertThatThrownBy(() -> TraceStore.find(List.of(), "last")).hasMessageContaining("run the team once first");
    }
}
