package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class BudgetTest {

    private static List<Turn> msgs(String... texts) {
        return java.util.Arrays.stream(texts).map(t -> new Turn(Role.USER, t)).toList();
    }

    @Test
    void callsAndCharactersAreCounted() {
        RunBudget b = RunBudget.of(5, 100, 60_000);

        b.charge(msgs("abc", "de"));
        b.charge(msgs("f"));

        assertThat(b.calls()).isEqualTo(2);
        assertThat(b.chars()).isEqualTo(6L);
    }

    @Test
    void theCallAfterTheLastAllowedOneIsRefused() {
        RunBudget b = RunBudget.of(2, 1000, 60_000);
        b.charge(msgs("a"));
        b.charge(msgs("b"));

        assertThatThrownBy(() -> b.charge(msgs("c")))
                .isInstanceOf(BudgetExceededException.class)
                .hasMessageContaining("more than 2 model calls");
        assertThat(b.calls()).isEqualTo(2);
    }

    @Test
    void aCallThatWouldGoOverTheCharacterLimitIsRefusedAndNotCounted() {
        RunBudget b = RunBudget.of(10, 10, 60_000);
        b.charge(msgs("123456"));

        assertThatThrownBy(() -> b.charge(msgs("12345")))
                .isInstanceOf(BudgetExceededException.class)
                .hasMessageContaining("more than 10 characters");
        assertThat(b.chars()).isEqualTo(6L);
        b.charge(msgs("1234"));
        assertThat(b.chars()).isEqualTo(10L);
    }

    @Test
    void timeIsMeasuredFromTheStartOfTheRun() {
        AtomicLong now = new AtomicLong(1_000);
        RunBudget b = new RunBudget(10, 1000, 500, now::get);
        now.set(1_500);
        b.charge(msgs("a"));

        now.set(1_501);

        assertThatThrownBy(() -> b.charge(msgs("b")))
                .isInstanceOf(BudgetExceededException.class)
                .hasMessageContaining("longer than 500 ms");
    }

    @Test
    void aBudgetedChatDoesNotCallTheModelOnceTheBudgetIsUsed() {
        AgentLoopTest.Script script = new AgentLoopTest.Script("one", "two");
        Chat chat = new BudgetedChat(script, RunBudget.of(1, 1000, 60_000));

        assertThat(chat.complete(msgs("hi"))).isEqualTo("one");
        assertThatThrownBy(() -> chat.complete(msgs("again"))).isInstanceOf(BudgetExceededException.class);

        assertThat(script.sent).hasSize(1);
    }

    @Test
    void aZeroBudgetStopsTheVeryFirstCall() {
        Chat chat = new BudgetedChat(new AgentLoopTest.Script("x"), RunBudget.of(0, 1000, 60_000));

        assertThatThrownBy(() -> chat.complete(msgs("hi"))).isInstanceOf(BudgetExceededException.class);
    }
}
