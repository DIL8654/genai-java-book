package dev.handsonai.context;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class HistoryWindowTest {

    @Test
    void keepsEverythingWhenItFits() {
        List<Turn> turns = List.of(Fixtures.userOf(10), Fixtures.assistantOf(10), Fixtures.userOf(10));
        assertThat(HistoryWindow.trim(turns, 30)).isEqualTo(turns);
    }

    @Test
    void keepsTheNewestTurnsInTheirOriginalOrder() {
        Turn a = Fixtures.userOf(10), b = Fixtures.assistantOf(10), c = Fixtures.userOf(10), d = Fixtures.assistantOf(10);
        // 25 tokens: only d and c fit (20). The kept run is c, d.
        assertThat(HistoryWindow.trim(List.of(a, b, c, d), 25)).containsExactly(c, d);
    }

    @Test
    void neverStartsWithAnAssistantTurn() {
        Turn a = Fixtures.userOf(10), b = Fixtures.assistantOf(10), c = Fixtures.userOf(10), d = Fixtures.assistantOf(10);
        // 35 tokens: b, c, d would fit, but b is an answer without its question, so it goes.
        assertThat(HistoryWindow.trim(List.of(a, b, c, d), 35)).containsExactly(c, d);
    }

    @Test
    void stopsAtTheFirstTurnThatDoesNotFitAndNeverSkipsOverIt() {
        Turn small = Fixtures.userOf(5), huge = Fixtures.assistantOf(100), recent = Fixtures.userOf(10);
        // The small old turn would fit, but a gap in the middle of a conversation is worse than a shorter history.
        assertThat(HistoryWindow.trim(List.of(small, huge, recent), 50)).containsExactly(recent);
    }

    @Test
    void returnsNothingWhenEvenTheNewestTurnIsTooBig() {
        assertThat(HistoryWindow.trim(List.of(Fixtures.userOf(50)), 20)).isEmpty();
    }

    @Test
    void handlesAnEmptyHistory() {
        assertThat(HistoryWindow.trim(List.of(), 100)).isEmpty();
    }
}
