package dev.handsonai.answer;

import java.util.List;

/** The result of packing: the messages to send, and a record of every choice made. */
public record Packed(List<Turn> messages, List<Item> passages, int historyKept, int historyTotal,
                     int systemTokens, int historyTokens, int referenceTokens, int tokens, int maxTokens,
                     List<String> notes) {

    /** One passage that was considered, with what happened to it. */
    public record Item(String name, int tokens, boolean kept, String reason) {}

    /** Tokens used by the question and the framing words around the reference material. */
    public int questionTokens() {
        return tokens - systemTokens - historyTokens - referenceTokens;
    }
}
