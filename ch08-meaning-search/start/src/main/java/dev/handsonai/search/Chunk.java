package dev.handsonai.search;

/** A piece of an article: small enough to be about one thing. The title stays with every piece. */
public record Chunk(String source, int index, String title, String text) {

    /** What gets embedded: the title and the text together, so a piece never loses what it is about. */
    public String embeddingInput() {
        return title + "\n" + text;
    }
}
