package dev.handsonai.answer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChecksTest {

    private static AnswerFlow.Answer answer(AnswerFlow.Status status, String... citedFiles) {
        List<AnswerFlow.Source> cited = new java.util.ArrayList<>();
        int n = 1;
        for (String file : citedFiles) {
            cited.add(new AnswerFlow.Source("S" + n++, new Hit(new Chunk(file, 0, "T", "x", "cloud"), 0.9)));
        }
        return new AnswerFlow.Answer(status, "text", cited, List.of(), null);
    }

    @Test
    void parsesAnswerAndNotFoundLinesAndSkipsCommentsAndBlankLines() {
        List<Checks.Question> questions = Checks.parse("""
                # a comment

                acme ; answer:a.md, b.json ; How do I do it?
                globex ; notfound ; What is the capital of Norway?
                """);

        assertThat(questions).hasSize(2);
        assertThat(questions.get(0).tenant()).isEqualTo("acme");
        assertThat(questions.get(0).expectedFiles()).containsExactly("a.md", "b.json");
        assertThat(questions.get(0).text()).isEqualTo("How do I do it?");
        assertThat(questions.get(1).expectsNotFound()).isTrue();
    }

    @Test
    void aQuestionMayContainASemicolon() {
        assertThat(Checks.parse("acme ; notfound ; One; two?").getFirst().text()).isEqualTo("One; two?");
    }

    @Test
    void aBadLineIsReportedWithItsNumber() {
        assertThatThrownBy(() -> Checks.parse("acme ; notfound ; ok\nacme ; maybe ; what?"))
                .hasMessageContaining("line 2");
        assertThatThrownBy(() -> Checks.parse("only one field")).hasMessageContaining("line 1");
    }

    @Test
    void anAnswerExpectationNeedsACitationFromAnExpectedFile() {
        Checks.Question q = Checks.parse("acme ; answer:a.md ; Q?").getFirst();

        assertThat(Checks.passed(q, answer(AnswerFlow.Status.ANSWERED, "a.md"))).isTrue();
        assertThat(Checks.passed(q, answer(AnswerFlow.Status.ANSWERED, "other.md", "a.md"))).isTrue();
        assertThat(Checks.passed(q, answer(AnswerFlow.Status.ANSWERED, "other.md"))).isFalse();
        assertThat(Checks.passed(q, answer(AnswerFlow.Status.NOT_FOUND))).isFalse();
        assertThat(Checks.passed(q, answer(AnswerFlow.Status.UNCITED))).isFalse();
    }

    @Test
    void aNotFoundExpectationOnlyPassesOnNotFound() {
        Checks.Question q = Checks.parse("acme ; notfound ; Q?").getFirst();

        assertThat(Checks.passed(q, answer(AnswerFlow.Status.NOT_FOUND))).isTrue();
        assertThat(Checks.passed(q, answer(AnswerFlow.Status.ANSWERED, "a.md"))).isFalse();
    }
}
