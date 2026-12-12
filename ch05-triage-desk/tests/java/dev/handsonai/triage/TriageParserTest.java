package dev.handsonai.triage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TriageParserTest {

    private static final String GOOD = """
            {"category": "access", "priority": "high", "summary": "SSO login loops for all users.",
             "needsHuman": false, "customerId": "c-1001"}""";

    @Test
    void acceptsAValidAnswer() {
        ParseResult result = TriageParser.parse(GOOD);

        assertThat(result.ok()).isTrue();
        assertThat(result.triage().category()).isEqualTo("access");
        assertThat(result.triage().customerId()).isEqualTo("c-1001");
    }

    @Test
    void findsJsonInsideProseAndCodeFences() {
        ParseResult result = TriageParser.parse("Sure! Here you go:\n```json\n" + GOOD + "\n```\nHope this helps.");

        assertThat(result.ok()).isTrue();
    }

    @Test
    void acceptsANullOrMissingCustomerId() {
        String noId = GOOD.replace(", \"customerId\": \"c-1001\"", "");
        String nullId = GOOD.replace("\"c-1001\"", "null");

        assertThat(TriageParser.parse(noId).triage().customerId()).isNull();
        assertThat(TriageParser.parse(nullId).triage().customerId()).isNull();
    }

    @Test
    void rejectsTextWithoutJson() {
        assertThat(TriageParser.parse("I think this is a billing problem.").errors())
                .containsExactly("No JSON object found in the reply.");
    }

    @Test
    void rejectsBrokenJson() {
        ParseResult result = TriageParser.parse("{\"category\": \"bug\",}");

        assertThat(result.ok()).isFalse();
        assertThat(result.errors().get(0)).startsWith("The reply is not valid JSON");
    }

    @Test
    void rejectsAValueOutsideTheAllowedList() {
        ParseResult result = TriageParser.parse(GOOD.replace("\"access\"", "\"login\""));

        assertThat(result.errors()).containsExactly("category must be one of billing, bug, access, question, other.");
    }

    @Test
    void rejectsTheWrongTypeForNeedsHuman() {
        ParseResult result = TriageParser.parse(GOOD.replace("false", "\"no\""));

        assertThat(result.errors()).containsExactly("needsHuman must be true or false (not a string).");
    }

    @Test
    void rejectsABadCustomerIdAndALongSummary() {
        String longSummary = "x".repeat(Triage.MAX_SUMMARY + 1);
        ParseResult result = TriageParser.parse(
                GOOD.replace("c-1001", "1001").replace("SSO login loops for all users.", longSummary));

        assertThat(result.errors()).containsExactly(
                "summary must be at most 200 characters.",
                "customerId must be null or look like c-1234.");
    }

    @Test
    void reportsEveryProblemAtOnce() {
        ParseResult result = TriageParser.parse("{\"category\": 5, \"priority\": \"soon\"}");

        assertThat(result.errors()).hasSize(4); // category, priority, summary, needsHuman
    }
}
