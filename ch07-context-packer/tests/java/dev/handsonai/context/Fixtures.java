package dev.handsonai.context;

import java.util.ArrayList;
import java.util.List;

/** Small helpers so each test reads in one line. */
final class Fixtures {

    private Fixtures() {}

    static Turn user(String text) {
        return new Turn(Role.USER, text);
    }

    static Turn assistant(String text) {
        return new Turn(Role.ASSISTANT, text);
    }

    /** A text of exactly {@code tokens} tokens by our estimate (four characters each). */
    static String text(int tokens) {
        return "x".repeat(tokens * 4);
    }

    /** A turn that costs exactly {@code tokens} tokens including the per-message overhead. */
    static Turn userOf(int tokens) {
        return user(text(tokens - Tokens.PER_MESSAGE));
    }

    static Turn assistantOf(int tokens) {
        return assistant(text(tokens - Tokens.PER_MESSAGE));
    }

    /** A model that records what it was sent and returns a fixed answer. */
    static final class FakeChat implements Chat {
        final List<List<Turn>> calls = new ArrayList<>();
        private final String reply;

        FakeChat(String reply) {
            this.reply = reply;
        }

        @Override
        public String complete(List<Turn> messages) {
            calls.add(messages);
            return reply;
        }
    }
}
