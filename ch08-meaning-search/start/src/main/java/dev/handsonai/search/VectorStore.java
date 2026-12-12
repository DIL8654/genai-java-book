package dev.handsonai.search;

import java.util.List;

/** Where vectors live. Every call names a tenant, so there is no way to search "everyone's" data by accident. */
public interface VectorStore {

    /** Add a piece, or replace the piece with the same source and index. */
    void upsert(String tenant, Chunk chunk, float[] vector);

    /** The {@code k} pieces of this tenant closest to the query, closest first. Other tenants are never looked at. */
    List<Hit> search(String tenant, float[] query, int k);

    int count(String tenant);
}
