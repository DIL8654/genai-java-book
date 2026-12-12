package dev.handsonai.context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Chooses which recent turns of a conversation still fit. */
public final class HistoryWindow {

    private HistoryWindow() {}

    /**
     * Keep the newest turns that fit in {@code budget} tokens.
     * Rules: walk from the newest turn backwards, stop at the first turn that does not fit (the kept turns
     * stay one unbroken run), return them in their original order, and never start with an assistant turn,
     * because an answer without its question confuses the model.
     */
    public static List<Turn> trim(List<Turn> turns, int budget) {
        List<Turn> kept = new ArrayList<>();
        int used = 0;
        for (int i = turns.size() - 1; i >= 0; i--) {
            int cost = Tokens.of(turns.get(i));
            if (used + cost > budget) {
                break;
            }
            used += cost;
            kept.add(turns.get(i));
        }
        Collections.reverse(kept);
        if (!kept.isEmpty() && kept.getFirst().role() == Role.ASSISTANT) {
            kept.removeFirst();
        }
        return kept;
    }
}
