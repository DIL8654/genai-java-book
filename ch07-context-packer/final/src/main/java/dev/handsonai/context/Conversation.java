package dev.handsonai.context;

import java.util.ArrayList;
import java.util.List;

/**
 * What the program remembers between calls: a short summary of old talk, and the recent turns word for word.
 * Only the customer's question and the answer are stored. The reference material is not, because it
 * would be sent again on every call and would never leave.
 */
public record Conversation(String summary, List<Turn> recent) {

    public static Conversation empty() {
        return new Conversation("", List.of());
    }

    public Conversation add(String question, String answer) {
        List<Turn> next = new ArrayList<>(recent);
        next.add(new Turn(Role.USER, question));
        next.add(new Turn(Role.ASSISTANT, answer));
        return new Conversation(summary, List.copyOf(next));
    }

    /** Tokens the conversation takes: the summary plus every recent turn. */
    public int tokens() {
        return Tokens.estimate(summary) + Tokens.of(recent);
    }
}
