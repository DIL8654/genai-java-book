package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EscalationTest {

    @Test
    void blankAndNullAreBlank() {
        assertThat(Escalation.reason(null)).isEqualTo("blank");
        assertThat(Escalation.reason("")).isEqualTo("blank");
        assertThat(Escalation.reason(" \n\t")).isEqualTo("blank");
    }

    @Test
    void plainTextIsFineEvenWithBracesInIt() {
        assertThat(Escalation.reason("Thirty days.")).isNull();
        assertThat(Escalation.reason("Use the {name} field")).isNull();
    }

    @Test
    void completeJsonIsFine() {
        assertThat(Escalation.reason("{\"tool\": \"lookup\", \"args\": {\"id\": \"T-1\"}}")).isNull();
        assertThat(Escalation.reason("  [1, 2, {\"a\": 1}]  ")).isNull();
    }

    @Test
    void jsonThatIsCutOffIsNotFine() {
        assertThat(Escalation.reason("{\"tool\": \"lookup\", \"args\": {\"id\": \"T-1\"")).isEqualTo("cut-off");
        assertThat(Escalation.reason("[1, 2")).isEqualTo("cut-off");
    }

    @Test
    void aQuoteThatIsNeverClosedIsCutOff() {
        assertThat(Escalation.reason("{\"final\": \"the answer is")).isEqualTo("cut-off");
    }

    @Test
    void bracesInsideAStringDoNotCount() {
        assertThat(Escalation.reason("{\"final\": \"use } and { in text\"}")).isNull();
        assertThat(Escalation.reason("{\"final\": \"she said \\\"hi\\\" }\"}")).isNull();
    }

    @Test
    void tooManyClosingBracketsAreNotBalancedEither() {
        assertThat(Escalation.reason("{\"a\": 1}}")).isEqualTo("cut-off");
    }
}
