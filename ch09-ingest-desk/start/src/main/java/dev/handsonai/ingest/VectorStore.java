package dev.handsonai.ingest;

import java.util.List;
import java.util.Optional;

/** Where vectors live. Every call names a tenant, so there is no way to search "everyone's" data by accident. */
public interface VectorStore {

    /** The hash stored for this source the last time it was indexed, or empty if it was never indexed. */
    Optional<String> hashOf(String tenant, String source);

    /** Replace ALL pieces of a source with these pieces, in one step: afterwards there are no old pieces left. */
    void replaceSource(String tenant, String source, String hash, List<Piece> pieces);

    /** Remove a source and all its pieces. */
    void deleteSource(String tenant, String source);

    /** The names of all indexed sources of this tenant. */
    List<String> sources(String tenant);

    /**
     * The {@code k} pieces of this tenant closest to the query, closest first. If {@code product} is not null,
     * only pieces for that product or for "general" are considered. Other tenants are never looked at.
     */
    List<Hit> search(String tenant, float[] query, int k, String product);

    int count(String tenant);
}
