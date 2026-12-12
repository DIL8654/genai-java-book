package dev.handsonai.costmeter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class MeteredChatTest {

    private static MeteredChat chat(Completion model, Ledger ledger, String budget) {
        var clock = Fixtures.clockAt(Fixtures.NOON);
        return new MeteredChat(model, "example-small", Fixtures.SMALL, 300, ledger,
                new BudgetGuard(ledger, new BigDecimal(budget), clock), clock);
    }

    @Test
    void usesTheTokenCountsTheProviderReportedAndWritesTheLedger() {
        Ledger ledger = new Ledger();

        MeteredChat.Answer a = chat(new SimulatedCompletion(800, 300), ledger, "1").ask("acme", "sys", "hello");

        assertThat(a.source()).isEqualTo("reported");
        assertThat(a.cost()).isEqualByComparingTo("0.0003");
        assertThat(ledger.entries()).hasSize(1);
        assertThat(ledger.entries().get(0).tenant()).isEqualTo("acme");
        assertThat(ledger.entries().get(0).inputTokens()).isEqualTo(800);
    }

    @Test
    void fallsBackToAnEstimateWhenTheProviderReportsNothing() {
        Completion silent = (system, user) -> new Completion.Result("a".repeat(40), null, null);

        MeteredChat.Answer a = chat(silent, new Ledger(), "1").ask("acme", "1234", "5678");

        assertThat(a.source()).isEqualTo("estimated");
        assertThat(a.usage().inputTokens()).isEqualTo(2);   // 8 characters
        assertThat(a.usage().outputTokens()).isEqualTo(10); // 40 characters
    }

    @Test
    void stopsBeforeTheModelIsCalledWhenTheBudgetIsGone() {
        AtomicInteger calls = new AtomicInteger();
        Completion counting = (system, user) -> {
            calls.incrementAndGet();
            return new Completion.Result("ok", 800L, 300L);
        };
        // Worst case is about 0.00018 for 300 output tokens, so a budget of 0.0002 allows exactly one call.
        MeteredChat chat = chat(counting, new Ledger(), "0.0004");

        chat.ask("acme", "s", "q"); // costs 0.0003 for real
        assertThatThrownBy(() -> chat.ask("acme", "s", "q")).isInstanceOf(BudgetExceededException.class);

        assertThat(calls.get()).isEqualTo(1); // the second call never reached the model
    }
}
