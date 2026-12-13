package dev.handsonai.answer;

/**
 * The knobs of the answer flow, all in one place.
 *
 * @param candidates   how many pieces the search returns before the gate looks at them
 * @param minScore     a piece closer than this is never used (cosine similarity, 0 to 1)
 * @param window       a piece this far below the best piece is not used either
 * @param maxPieces    the most pieces that may go into one prompt
 * @param budgetTokens the most tokens one prompt may use (chapter 7's packer enforces it)
 * @param historyTurns how many saved turns are read from the conversation
 */
public record Settings(int candidates, double minScore, double window, int maxPieces, int budgetTokens, int historyTurns) {

    public static Settings defaults() {
        return new Settings(8, 0.55, 0.12, 4, 3000, 6);
    }
}
