package dev.handsonai.ingest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

/** The same behaviour as the database store, in a list. Tests use it. */
public final class InMemoryVectorStore implements VectorStore {

    private record Row(String tenant, Chunk chunk, float[] vector) {}

    private final List<Row> rows = new ArrayList<>();
    private final Map<String, String> hashes = new HashMap<>();

    private static String key(String tenant, String source) {
        return tenant + "\u0000" + source;
    }

    @Override
    public Optional<String> hashOf(String tenant, String source) {
        return Optional.ofNullable(hashes.get(key(tenant, source)));
    }

    @Override
    public void replaceSource(String tenant, String source, String hash, List<Piece> pieces) {
        rows.removeIf(r -> r.tenant().equals(tenant) && r.chunk().source().equals(source));
        for (Piece p : pieces) {
            rows.add(new Row(tenant, p.chunk(), p.vector()));
        }
        hashes.put(key(tenant, source), hash);
    }

    @Override
    public void deleteSource(String tenant, String source) {
        rows.removeIf(r -> r.tenant().equals(tenant) && r.chunk().source().equals(source));
        hashes.remove(key(tenant, source));
    }

    @Override
    public List<String> sources(String tenant) {
        String prefix = tenant + "\u0000";
        TreeSet<String> names = new TreeSet<>();
        for (String k : hashes.keySet()) {
            if (k.startsWith(prefix)) {
                names.add(k.substring(prefix.length()));
            }
        }
        return new ArrayList<>(names);
    }

    @Override
    public List<Hit> search(String tenant, float[] query, int k, String product) {
        return rows.stream()
                .filter(r -> r.tenant().equals(tenant))
                .filter(r -> product == null || r.chunk().product().equals(product) || r.chunk().product().equals("general"))
                .map(r -> new Hit(r.chunk(), Vectors.cosine(query, r.vector())))
                .sorted(Comparator.comparingDouble(Hit::score).reversed())
                .limit(k)
                .toList();
    }

    @Override
    public int count(String tenant) {
        return (int) rows.stream().filter(r -> r.tenant().equals(tenant)).count();
    }
}
