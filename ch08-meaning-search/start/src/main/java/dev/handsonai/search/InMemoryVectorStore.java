package dev.handsonai.search;

import java.util.ArrayList;
import java.util.List;

/** The same behaviour as the database store, in a list. Tests and the `compare` command use it. */
public final class InMemoryVectorStore implements VectorStore {

    private record Row(String tenant, Chunk chunk, float[] vector) {}

    private final List<Row> rows = new ArrayList<>();

    @Override
    public void upsert(String tenant, Chunk chunk, float[] vector) {
        rows.removeIf(r -> r.tenant().equals(tenant) && r.chunk().source().equals(chunk.source())
                && r.chunk().index() == chunk.index());
        rows.add(new Row(tenant, chunk, vector));
    }

    /**
     * The lab. Rules: look only at rows of this tenant (filter FIRST), score each row with
     * {@link Vectors#cosine}, sort best first, and return at most {@code k} hits.
     */
    @Override
    public List<Hit> search(String tenant, float[] query, int k) {
        // LAB: write this (book section 8.10).
        //   1. Keep only the rows whose tenant equals the tenant asked for.
        //   2. Make a Hit for each row: new Hit(row.chunk(), Vectors.cosine(query, row.vector())).
        //   3. Sort by score, highest first, and keep the first k.
        return new ArrayList<>();
    }

    @Override
    public int count(String tenant) {
        return (int) rows.stream().filter(r -> r.tenant().equals(tenant)).count();
    }
}
