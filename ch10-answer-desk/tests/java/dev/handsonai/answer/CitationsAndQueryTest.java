package dev.handsonai.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CitationsAndQueryTest {

    @Test
    void findsASingleLabel() {
        assertThat(Citations.labels("Press Enable. [S1]")).containsExactly("S1");
    }

    @Test
    void findsLabelsInOneBracketAndInSeveralBrackets() {
        assertThat(Citations.labels("One [S1, S3]. Two [S2][S4].")).containsExactly("S1", "S3", "S2", "S4");
    }

    @Test
    void eachLabelCountsOnceInTheOrderItFirstAppears() {
        assertThat(Citations.labels("A [S2]. B [S1]. C [S2].")).containsExactly("S2", "S1");
    }

    @Test
    void ignoresCaseAndSpaces() {
        assertThat(Citations.labels("Yes [ s1 ] and [S2 ; s3]")).containsExactly("S1", "S2", "S3");
    }

    @Test
    void textWithoutALabelHasNoCitations() {
        assertThat(Citations.labels("Press Enable. (Source 1) [1] [Sx] S1")).isEmpty();
    }

    @Test
    void aLongQuestionIsSearchedAsItIs() {
        List<Turn> history = List.of(new Turn(Role.USER, "How do I set up SSO?"), new Turn(Role.ASSISTANT, "Open Settings. [S1]"));

        assertThat(QueryBuilder.searchText(history, "How long does an export take for a big workspace?"))
                .isEqualTo("How long does an export take for a big workspace?");
    }

    @Test
    void aShortFollowUpGetsThePreviousCustomerQuestionInFront() {
        List<Turn> history = List.of(new Turn(Role.USER, "How do I set up SSO?"), new Turn(Role.ASSISTANT, "Open Settings. [S1]"));

        assertThat(QueryBuilder.searchText(history, "And on the server?")).isEqualTo("How do I set up SSO? And on the server?");
    }

    @Test
    void aShortQuestionWithNoHistoryIsSearchedAsItIs() {
        assertThat(QueryBuilder.searchText(List.of(), "And on the server?")).isEqualTo("And on the server?");
    }

    @Test
    void theNewestCustomerQuestionIsUsed() {
        List<Turn> history = List.of(new Turn(Role.USER, "first question here"), new Turn(Role.ASSISTANT, "a"),
                new Turn(Role.USER, "second question here"), new Turn(Role.ASSISTANT, "b"));

        assertThat(QueryBuilder.searchText(history, "And why?")).isEqualTo("second question here And why?");
    }
}
