package dev.handsonai.tokenlab;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class TokenLabTest {

    @Test
    void sameDirectionScoresOne() {
        assertThat(Similarity.cosine(new float[] {1, 2, 3}, new float[] {2, 4, 6})).isCloseTo(1.0, within6());
    }

    @Test
    void rightAngleScoresZero() {
        assertThat(Similarity.cosine(new float[] {1, 0}, new float[] {0, 5})).isCloseTo(0.0, within6());
    }

    @Test
    void oppositeDirectionScoresMinusOne() {
        assertThat(Similarity.cosine(new float[] {1, 1}, new float[] {-1, -1})).isCloseTo(-1.0, within6());
    }

    @Test
    void allZeroVectorScoresZeroInsteadOfDividingByZero() {
        assertThat(Similarity.cosine(new float[] {0, 0}, new float[] {1, 1})).isEqualTo(0.0);
    }

    @Test
    void differentLengthsAreRejected() {
        assertThatThrownBy(() -> Similarity.cosine(new float[] {1, 2}, new float[] {1, 2, 3}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ranksBestFirstAndKeepsOnlyTheTop() {
        List<Candidate> items = List.of(
                new Candidate("far", new float[] {0, 1}),
                new Candidate("close", new float[] {1, 0.1f}),
                new Candidate("same", new float[] {1, 0}));

        List<Match> top = Similarity.rank(new float[] {1, 0}, items, 2);

        assertThat(top).extracting(Match::text).containsExactly("same", "close");
    }

    @Test
    void piecesAreSeparatedAndWhitespaceIsVisible() {
        assertThat(TokenReport.pieces(List.of("Hello", " world", "\n"))).isEqualTo("Hello| world|\\n");
    }

    @Test
    void summaryShowsCharactersPerToken() {
        assertThat(TokenReport.summary("0123456789", 4))
                .isEqualTo("4 tokens, 10 characters, 2.5 characters per token");
    }

    @Test
    void compareShowsTheDifference() {
        assertThat(TokenReport.compare(40, 50)).isEqualTo("estimate 40, model reported 50: off by 10 (20%)");
    }

    @Test
    void compareSaysWhenTheModelReportedNothing() {
        assertThat(TokenReport.compare(40, null)).isEqualTo("estimate 40, the model reported no usage");
    }

    private static org.assertj.core.data.Offset<Double> within6() {
        return org.assertj.core.data.Offset.offset(1e-6);
    }
}
