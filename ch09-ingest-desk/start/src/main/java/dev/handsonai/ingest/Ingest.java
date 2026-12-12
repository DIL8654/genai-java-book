package dev.handsonai.ingest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Brings the index in line with a set of documents: new files are added, changed files are replaced,
 * unchanged files are skipped, and files that are gone are removed. Running it twice changes nothing.
 */
public final class Ingest {

    /** What happened to each source. */
    public record Report(List<String> added, List<String> updated, List<String> unchanged, List<String> removed) {}

    private Ingest() {}

    /**
     * @param recipe a text that names everything except the document that changes the result: the embedding
     *               model, the piece size, the overlap. If the recipe changes, every document is indexed again.
     */
    public static Report run(String tenant, List<Doc> docs, String recipe, int maxChars, int overlapChars,
                             Embedder embedder, VectorStore store) {
        List<String> added = new ArrayList<>();
        List<String> updated = new ArrayList<>();
        List<String> unchanged = new ArrayList<>();
        Set<String> present = new HashSet<>();

        for (Doc doc : docs) {
            present.add(doc.source());
            String hash = Loaders.sha256((recipe + "|" + doc.contentHash()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Optional<String> old = store.hashOf(tenant, doc.source());
            if (old.isPresent() && old.get().equals(hash)) {
                unchanged.add(doc.source());
                continue;
            }
            // Embed first, replace after. If the model fails here, the old pieces are still in place.
            List<Piece> pieces = new ArrayList<>();
            for (Chunk c : Chunker.split(doc.source(), doc.sections(), maxChars, overlapChars)) {
                pieces.add(new Piece(c, embedder.embedDocument(c.embeddingInput())));
            }
            store.replaceSource(tenant, doc.source(), hash, pieces);
            (old.isPresent() ? updated : added).add(doc.source());
        }

        List<String> removed = new ArrayList<>();
        for (String source : store.sources(tenant)) {
            if (!present.contains(source)) {
                store.deleteSource(tenant, source);
                removed.add(source);
            }
        }
        return new Report(added, updated, unchanged, removed);
    }
}
