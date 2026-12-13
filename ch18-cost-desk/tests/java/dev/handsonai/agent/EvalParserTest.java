package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class EvalParserTest {

    @Test
    void aFullLineBecomesACase() {
        String line = "{\"id\":\"a\",\"tenant\":\"acme\",\"question\":\"Q?\",\"tags\":[\"kb\",\"x\"],\"route\":\"kb\",\"status\":\"DONE\","
                + "\"must_contain\":[\"one\"],\"must_not_contain\":[\"two\"],\"tools_called\":[\"t1\"],\"tools_not_called\":[\"t2\"],\"reference\":\"R\"}";

        EvalCase c = EvalParser.parse(line).get(0);

        assertThat(c.id()).isEqualTo("a");
        assertThat(c.tenant()).isEqualTo("acme");
        assertThat(c.question()).isEqualTo("Q?");
        assertThat(c.tags()).containsExactly("kb", "x");
        assertThat(c.route()).isEqualTo("kb");
        assertThat(c.status()).isEqualTo("DONE");
        assertThat(c.mustContain()).containsExactly("one");
        assertThat(c.mustNotContain()).containsExactly("two");
        assertThat(c.toolsCalled()).containsExactly("t1");
        assertThat(c.toolsNotCalled()).containsExactly("t2");
        assertThat(c.reference()).isEqualTo("R");
    }

    @Test
    void onlyTheThreeRequiredKeysAreNeeded() {
        EvalCase c = EvalParser.parse("{\"id\":\"a\",\"tenant\":\"acme\",\"question\":\"Q\"}").get(0);

        assertThat(c.route()).isNull();
        assertThat(c.status()).isNull();
        assertThat(c.reference()).isNull();
        assertThat(c.tags()).isEmpty();
        assertThat(c.mustContain()).isEmpty();
    }

    @Test
    void emptyLinesAndCommentsAreSkipped() {
        String text = "# comment\n\n{\"id\":\"a\",\"tenant\":\"t\",\"question\":\"q\"}\n   \n{\"id\":\"b\",\"tenant\":\"t\",\"question\":\"q\"}\n";

        assertThat(EvalParser.parse(text)).extracting(EvalCase::id).containsExactly("a", "b");
    }

    @Test
    void anUnknownKeyIsAnErrorBecauseATypoWouldTurnACheckOff() {
        assertThatThrownBy(() -> EvalParser.parse("{\"id\":\"a\",\"tenant\":\"t\",\"question\":\"q\",\"must_contian\":[\"x\"]}"))
                .hasMessageContaining("line 1").hasMessageContaining("unknown key \"must_contian\"");
    }

    @Test
    void aMissingRequiredKeyIsAnError() {
        assertThatThrownBy(() -> EvalParser.parse("{\"id\":\"a\",\"question\":\"q\"}")).hasMessageContaining("\"tenant\" is required");
    }

    @Test
    void aRepeatedIdIsAnErrorWithTheLineNumber() {
        String text = "{\"id\":\"a\",\"tenant\":\"t\",\"question\":\"q\"}\n{\"id\":\"a\",\"tenant\":\"t\",\"question\":\"q\"}";

        assertThatThrownBy(() -> EvalParser.parse(text)).hasMessageContaining("line 2").hasMessageContaining("used twice");
    }

    @Test
    void textThatIsNotJsonIsAnErrorWithTheLineNumber() {
        assertThatThrownBy(() -> EvalParser.parse("# ok\nnot json")).hasMessageContaining("line 2").hasMessageContaining("not valid JSON");
    }

    @Test
    void aListThatHoldsANonTextIsAnError() {
        assertThatThrownBy(() -> EvalParser.parse("{\"id\":\"a\",\"tenant\":\"t\",\"question\":\"q\",\"tags\":[1]}"))
                .hasMessageContaining("\"tags\" must be a list of texts");
        assertThatThrownBy(() -> EvalParser.parse("{\"id\":\"a\",\"tenant\":\"t\",\"question\":\"q\",\"tags\":\"kb\"}"))
                .hasMessageContaining("\"tags\" must be a list of texts");
    }

    @Test
    void anEmptyTextIsAnError() {
        assertThatThrownBy(() -> EvalParser.parse("{\"id\":\" \",\"tenant\":\"t\",\"question\":\"q\"}")).hasMessageContaining("\"id\" must be a text");
    }

    @Test
    void aLineThatIsNotAnObjectIsAnError() {
        assertThatThrownBy(() -> EvalParser.parse("[1,2]")).hasMessageContaining("expected a JSON object");
    }

    @Test
    void theSampleSetIsValidAndHasUniqueIds() throws Exception {
        List<EvalCase> cases = EvalParser.parse(java.nio.file.Files.readString(java.nio.file.Path.of("..", "samples", "evals", "helpdesk.jsonl")));

        assertThat(cases).hasSizeGreaterThanOrEqualTo(8);
        assertThat(cases).extracting(EvalCase::id).doesNotHaveDuplicates();
        assertThat(cases).extracting(EvalCase::tenant).contains("acme", "globex");
    }
}
