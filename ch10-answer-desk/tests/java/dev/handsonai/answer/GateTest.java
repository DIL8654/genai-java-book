package dev.handsonai.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class GateTest {

    private static Hit hit(double score) {
        return new Hit(new Chunk("a.md", 0, "T", "text", "cloud"), score);
    }

    private static List<Hit> hits(double... scores) {
        return java.util.Arrays.stream(scores).mapToObj(GateTest::hit).toList();
    }

    private static List<Boolean> keptFlags(List<Decision> decisions) {
        return decisions.stream().map(Decision::kept).toList();
    }

    @Test
    void thereIsOneDecisionPerHitInTheSameOrder() {
        List<Hit> hits = hits(0.9, 0.8, 0.2);

        List<Decision> decisions = Gate.decide(hits, 0.5, 0.5, 5);

        assertThat(decisions).hasSize(3);
        assertThat(decisions.get(0).hit()).isEqualTo(hits.get(0));
        assertThat(decisions.get(2).hit()).isEqualTo(hits.get(2));
    }

    @Test
    void aScoreBelowTheMinimumIsDropped() {
        List<Decision> decisions = Gate.decide(hits(0.80, 0.60, 0.40), 0.55, 1.0, 5);

        assertThat(keptFlags(decisions)).containsExactly(true, true, false);
        assertThat(decisions.get(2).reason()).contains("below the minimum");
    }

    @Test
    void aScoreFarBelowTheBestIsDroppedEvenIfItPassesTheMinimum() {
        List<Decision> decisions = Gate.decide(hits(0.90, 0.85, 0.60), 0.50, 0.12, 5);

        assertThat(keptFlags(decisions)).containsExactly(true, true, false);
        assertThat(decisions.get(2).reason()).contains("below the best piece");
    }

    @Test
    void aScoreExactlyAtTheMinimumOrTheEdgeOfTheWindowIsKept() {
        List<Decision> decisions = Gate.decide(hits(0.80, 0.70, 0.60), 0.60, 0.20, 5);

        assertThat(keptFlags(decisions)).containsExactly(true, true, true);
    }

    @Test
    void atMostMaxPiecesAreKeptAndTheBestOnesWin() {
        List<Decision> decisions = Gate.decide(hits(0.90, 0.88, 0.86, 0.84), 0.50, 0.50, 2);

        assertThat(keptFlags(decisions)).containsExactly(true, true, false, false);
        assertThat(decisions.get(2).reason()).contains("limit of 2");
    }

    @Test
    void piecesDroppedByAnEarlierRuleDoNotUseUpTheLimit() {
        List<Decision> decisions = Gate.decide(hits(0.90, 0.30, 0.89), 0.50, 0.50, 2);

        assertThat(keptFlags(decisions)).containsExactly(true, false, true);
    }

    @Test
    void ifTheBestScoreIsBelowTheMinimumNothingIsKept() {
        List<Decision> decisions = Gate.decide(hits(0.45, 0.40, 0.30), 0.55, 0.12, 5);

        assertThat(keptFlags(decisions)).containsExactly(false, false, false);
    }

    @Test
    void noHitsMeansNoDecisions() {
        assertThat(Gate.decide(List.of(), 0.55, 0.12, 4)).isEmpty();
    }

    @Test
    void aKeptHitHasNoReason() {
        assertThat(Gate.decide(hits(0.9), 0.5, 0.1, 1).getFirst().reason()).isEqualTo("");
    }
}
