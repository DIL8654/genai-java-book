package dev.handsonai.answer;

/**
 * A piece of a document: small enough to be about one thing. The title (the heading path) stays with every piece.
 * The product says which product the piece is about, or "general" when it applies to all of them.
 */
public record Chunk(String source, int index, String title, String text, String product) {

    /** What gets embedded: the title and the text together, so a piece never loses what it is about. */
    public String embeddingInput() {
        return title + "\n" + text;
    }
}
