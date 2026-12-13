package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ReleaseCheckTest {

    static final Path SAMPLES = Path.of("../samples/release");

    static String check(String candidate) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ReleaseCheck.run(SAMPLES.resolve("baseline.json").toString(), SAMPLES.resolve(candidate).toString(), ReleaseSettings.defaults(), new PrintStream(bytes));
        return bytes.toString();
    }

    static int code(String base, String candidate) {
        return ReleaseCheck.run(base, candidate, ReleaseSettings.defaults(), new PrintStream(new ByteArrayOutputStream()));
    }

    @Test
    void aGoodCandidateIsZero() {
        assertThat(code(SAMPLES.resolve("baseline.json").toString(), SAMPLES.resolve("candidate-good.json").toString())).isEqualTo(0);
    }

    @Test
    void aBadCandidateIsOneAndTheReasonsArePrinted() {
        String text = check("candidate-bad.json");
        assertThat(text).contains("no-go: cases removed:");
        assertThat(text).contains("no-go: 2 regression(s):");
        assertThat(text).contains("RELEASE: NO-GO (");
        assertThat(code(SAMPLES.resolve("baseline.json").toString(), SAMPLES.resolve("candidate-bad.json").toString())).isEqualTo(1);
    }

    @Test
    void theComparisonOfChapter15IsPrintedFirst() {
        assertThat(check("candidate-good.json")).startsWith("pass rate: ");
    }

    @Test
    void aMissingFileIsOneLineAndTwo() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int code = ReleaseCheck.run("nope.json", SAMPLES.resolve("baseline.json").toString(), ReleaseSettings.defaults(), new PrintStream(bytes));
        assertThat(code).isEqualTo(2);
        assertThat(bytes.toString()).startsWith("error: ");
    }

    @Test
    void aFileThatIsNotAReportIsOneLineAndTwo() throws Exception {
        Path junk = Files.createTempFile("junk", ".json");
        Files.writeString(junk, "{\"hello\": 1}");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int code = ReleaseCheck.run(junk.toString(), junk.toString(), ReleaseSettings.defaults(), new PrintStream(bytes));
        assertThat(code).isEqualTo(2);
        assertThat(bytes.toString()).isEqualTo("error: this is not an evaluation report\n");
    }
}
