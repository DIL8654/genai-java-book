package dev.handsonai.ingest;

import java.util.List;
import java.util.Map;

/**
 * A toy that fakes meaning with a hand-made word list, so you can see the mechanics offline.
 * Words that mean about the same thing count towards the same dimension. It is NOT how a real model works:
 * a real model learns thousands of such directions from data, and needs no list.
 */
public final class ToyEmbedder implements Embedder {

    static final List<String> CONCEPTS = List.of("access", "billing", "export", "problem", "other");

    private static final Map<String, String> WORD_TO_CONCEPT = Map.ofEntries(
            Map.entry("login", "access"), Map.entry("log", "access"), Map.entry("sign", "access"),
            Map.entry("signin", "access"), Map.entry("password", "access"), Map.entry("authentication", "access"),
            Map.entry("locked", "access"), Map.entry("access", "access"), Map.entry("sso", "access"),
            Map.entry("enter", "access"), Map.entry("membership", "access"),
            Map.entry("invoice", "billing"), Map.entry("invoices", "billing"), Map.entry("billing", "billing"),
            Map.entry("charged", "billing"), Map.entry("refund", "billing"), Map.entry("payment", "billing"),
            Map.entry("seats", "billing"), Map.entry("price", "billing"),
            Map.entry("export", "export"), Map.entry("download", "export"), Map.entry("backup", "export"),
            Map.entry("zip", "export"), Map.entry("csv", "export"), Map.entry("data", "export"),
            Map.entry("error", "problem"), Map.entry("fails", "problem"), Map.entry("failing", "problem"),
            Map.entry("failed", "problem"), Map.entry("broken", "problem"), Map.entry("cannot", "problem"),
            Map.entry("problem", "problem"), Map.entry("wrong", "problem"), Map.entry("issue", "problem"));

    @Override
    public float[] embedDocument(String text) {
        return embed(text);
    }

    @Override
    public float[] embedQuery(String text) {
        return embed(text);
    }

    @Override
    public int dimension() {
        return CONCEPTS.size();
    }

    private static float[] embed(String text) {
        float[] v = new float[CONCEPTS.size()];
        for (String word : text.toLowerCase().split("[^a-z]+")) {
            if (word.length() < 3) {
                continue;
            }
            String concept = WORD_TO_CONCEPT.getOrDefault(word, "other");
            // Everyday words count for little. Words from the list count for a lot.
            v[CONCEPTS.indexOf(concept)] += concept.equals("other") ? 0.1f : 1f;
        }
        return v;
    }
}
