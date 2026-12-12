package dev.handsonai.context;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompactorAndSamplesTest {

    /** A summarizer that needs no model. It records what it was given. */
    private static final class FakeSummarizer implements Summarizer {
        List<Turn> seen;
        String previous;
        boolean fail;

        @Override
        public String summarize(String previousSummary, List<Turn> older) {
            if (fail) {
                throw new IllegalStateException("model down");
            }
            previous = previousSummary;
            seen = older;
            return "SUMMARY";
        }
    }

    private static Conversation longConversation() {
        // Eight turns of 20 tokens: 160 tokens in all.
        return new Conversation("", List.of(
                Fixtures.userOf(20), Fixtures.assistantOf(20), Fixtures.userOf(20), Fixtures.assistantOf(20),
                Fixtures.userOf(20), Fixtures.assistantOf(20), Fixtures.userOf(20), Fixtures.assistantOf(20)));
    }

    @Test
    void leavesAShortConversationAlone() {
        FakeSummarizer s = new FakeSummarizer();
        Compactor.Result r = Compactor.compact(longConversation(), 200, s);

        assertThat(r.summarised()).isFalse();
        assertThat(r.conversation().recent()).hasSize(8);
        assertThat(s.seen).isNull();
    }

    @Test
    void foldsOlderTurnsIntoTheSummaryAndKeepsTheNewest() {
        FakeSummarizer s = new FakeSummarizer();
        Conversation c = longConversation();
        Compactor.Result r = Compactor.compact(c, 100, s); // half the budget, 50 tokens, keeps 2 turns

        assertThat(r.summarised()).isTrue();
        assertThat(r.conversation().summary()).isEqualTo("SUMMARY");
        assertThat(r.conversation().recent()).hasSize(2).isEqualTo(c.recent().subList(6, 8));
        assertThat(s.seen).hasSize(6).isEqualTo(c.recent().subList(0, 6));
    }

    @Test
    void passesThePreviousSummaryOnSoNothingIsForgottenTwice() {
        FakeSummarizer s = new FakeSummarizer();
        Conversation c = new Conversation("Customer uses Okta.", longConversation().recent());
        Compactor.compact(c, 100, s);

        assertThat(s.previous).isEqualTo("Customer uses Okta.");
    }

    @Test
    void ifTheSummaryFailsItDropsTheOldTurnsAndKeepsGoing() {
        FakeSummarizer s = new FakeSummarizer();
        s.fail = true;
        Conversation c = new Conversation("Customer uses Okta.", longConversation().recent());
        Compactor.Result r = Compactor.compact(c, 100, s);

        assertThat(r.failed()).isTrue();
        assertThat(r.summarised()).isFalse();
        assertThat(r.conversation().summary()).isEqualTo("Customer uses Okta.");
        assertThat(r.conversation().recent()).hasSize(2);
    }

    @Test
    void addStoresOnlyTheQuestionAndTheAnswer() {
        Conversation c = Conversation.empty().add("How?", "Like this.");
        assertThat(c.recent()).containsExactly(Fixtures.user("How?"), Fixtures.assistant("Like this."));
        assertThat(c.tokens()).isEqualTo(Tokens.of(c.recent()));
    }

    @Test
    void theModelSummarizerSendsThePreviousSummaryAndTheOldTurns() {
        Fixtures.FakeChat chat = new Fixtures.FakeChat("  Short summary.  ");
        String out = new ModelSummarizer(chat).summarize("Earlier: Okta.", List.of(Fixtures.user("It fails."), Fixtures.assistant("Which code?")));

        assertThat(out).isEqualTo("Short summary.");
        List<Turn> sent = chat.calls.getFirst();
        assertThat(sent.getFirst().role()).isEqualTo(Role.SYSTEM);
        assertThat(sent.getLast().text()).contains("Earlier summary:", "Earlier: Okta.", "Customer: It fails.", "Assistant: Which code?");
    }

    @Test
    void parsesASavedConversation() {
        List<Turn> turns = Samples.parseHistory(List.of("user: Hi", "assistant: Hello", "", "# a comment"));
        assertThat(turns).containsExactly(Fixtures.user("Hi"), Fixtures.assistant("Hello"));
    }

    @Test
    void theRealSamplesPackAsTheChapterSays() throws Exception {
        Path dir = Path.of("../samples");
        List<Doc> kb = Samples.knowledgeBase(dir);
        assertThat(kb).hasSize(6);
        assertThat(Samples.history(dir)).hasSize(8);

        String q = "My SSO test shows an error. What do the error codes mean?";
        Packed p = new ContextPacker(1200).pack(Samples.system(dir), "", Samples.history(dir), Relevance.rank(q, kb), q);

        assertThat(p.docs()).extracting(Packed.Item::name).containsExactly("sso-troubleshooting", "community-sso-tip", "sso-setup");
        assertThat(p.docs()).allMatch(Packed.Item::kept);
        assertThat(p.notes()).anyMatch(n -> n.contains("community-sso-tip"));
    }
}
