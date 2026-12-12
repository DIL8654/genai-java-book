package dev.handsonai.context;

/** The rough token rule from chapters 3 and 6: about four characters per token, rounded up. */
public final class Tokens {

    /** Extra tokens every message costs for its role and framing. A rough, round number. */
    public static final int PER_MESSAGE = 4;

    private Tokens() {}

    public static int estimate(String text) {
        return (text.length() + 3) / 4;
    }

    public static int of(Turn turn) {
        return estimate(turn.text()) + PER_MESSAGE;
    }

    public static int of(java.util.List<Turn> turns) {
        int total = 0;
        for (Turn t : turns) {
            total += of(t);
        }
        return total;
    }
}
