package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TraceRenderTest {

    @Test
    void theHeaderGivesTheEndAndTheCounts() {
        String text = TraceRender.render(TraceStoreTest.trace("run-1", "DONE"));

        assertThat(text).startsWith("trace run-1  acme  DONE  route=tickets  4210 ms");
        assertThat(text).contains("model calls 1 (0 failed)");
        assertThat(text).contains("tokens in 250, out 40 (estimated)");
        assertThat(text).contains("tool calls 1");
        assertThat(text).contains("question: What is T-1001?");
    }

    @Test
    void aChildIsIndentedUnderItsParent() {
        String[] lines = TraceRender.render(TraceStoreTest.trace("run-1", "DONE")).split("\n");

        assertThat(lines[3]).startsWith("  run ");
        assertThat(lines[4]).startsWith("    model ");
        assertThat(lines[5]).startsWith("    tool ");
    }

    @Test
    void aModelSpanShowsTokensAndAFailedToolShowsItsError() {
        String text = TraceRender.render(TraceStoreTest.trace("run-1", "DONE"));

        assertThat(text).contains("in 250, out 40");
        assertThat(text).contains("error: IllegalArgumentException: say \"why\"");
    }

    @Test
    void anEmptyRouteIsShownAsADash() {
        Trace t = TraceStoreTest.trace("run-1", "ERROR");
        Trace noRoute = new Trace(t.id(), t.tenant(), t.question(), "", t.status(), t.startMs(), t.endMs(), t.spans());

        assertThat(TraceRender.render(noRoute)).contains("route=-");
    }

    @Test
    void theSummaryIsOneLine() {
        String line = TraceRender.summary(TraceStoreTest.trace("run-1", "DONE"));

        assertThat(line.contains("\n")).isFalse();
        assertThat(line).contains("run-1");
        assertThat(line).contains("4210 ms");
        assertThat(line).contains("What is T-1001?");
    }
}
