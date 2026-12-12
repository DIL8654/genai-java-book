package dev.handsonai.search;

import java.util.List;
import java.util.Map;

/** Reads articles, cuts them into pieces, embeds each piece, and stores it. Safe to run again: pieces are replaced. */
public final class Indexer {

    private Indexer() {}

    /** @param articles article name to markdown text. Returns how many pieces were stored. */
    public static int index(String tenant, Map<String, String> articles, int maxChars, Embedder embedder, VectorStore store) {
        int stored = 0;
        for (var article : articles.entrySet()) {
            List<Chunk> chunks = Chunker.split(article.getKey(), article.getValue(), maxChars);
            for (Chunk c : chunks) {
                store.upsert(tenant, c, embedder.embedDocument(c.embeddingInput()));
                stored++;
            }
        }
        return stored;
    }
}
