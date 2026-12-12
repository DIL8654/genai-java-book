package dev.handsonai.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StoresTest {

    private static Chunk chunk(String source, int index) {
        return new Chunk(source, index, source, "text of " + source);
    }

    @Test
    void returnsTheClosestPiecesFirstAndNoMoreThanK() {
        InMemoryVectorStore store = new InMemoryVectorStore();
        store.upsert("acme", chunk("far", 0), new float[] {0, 1});
        store.upsert("acme", chunk("near", 0), new float[] {1, 0.1f});
        store.upsert("acme", chunk("middle", 0), new float[] {1, 1});

        List<Hit> hits = store.search("acme", new float[] {1, 0}, 2);

        assertThat(hits).extracting(h -> h.chunk().source()).containsExactly("near", "middle");
        assertThat(hits.getFirst().score()).isGreaterThan(hits.getLast().score());
    }

    @Test
    void neverReturnsAnotherTenantsPiecesEvenWhenTheyAreTheBestMatch() {
        InMemoryVectorStore store = new InMemoryVectorStore();
        store.upsert("globex", chunk("globex-secret", 0), new float[] {1, 0});
        store.upsert("acme", chunk("acme-article", 0), new float[] {0, 1});

        List<Hit> hits = store.search("acme", new float[] {1, 0}, 5);

        assertThat(hits).extracting(h -> h.chunk().source()).containsExactly("acme-article");
        assertThat(store.search("nobody", new float[] {1, 0}, 5)).isEmpty();
    }

    @Test
    void upsertReplacesThePieceWithTheSameSourceAndIndex() {
        InMemoryVectorStore store = new InMemoryVectorStore();
        store.upsert("acme", chunk("a", 0), new float[] {1, 0});
        store.upsert("acme", chunk("a", 0), new float[] {0, 1});
        store.upsert("acme", chunk("a", 1), new float[] {1, 1});

        assertThat(store.count("acme")).isEqualTo(2);
        assertThat(store.search("acme", new float[] {0, 1}, 1).getFirst().chunk().index()).isEqualTo(0);
    }

    @Test
    void theConversationStoreReturnsTheNewestTurnsOldestFirst() {
        InMemoryConversationStore store = new InMemoryConversationStore();
        store.append("acme", "c1", Role.USER, "one");
        store.append("acme", "c1", Role.ASSISTANT, "two");
        store.append("acme", "c1", Role.USER, "three");

        assertThat(store.recent("acme", "c1", 2)).containsExactly(new Turn(Role.ASSISTANT, "two"), new Turn(Role.USER, "three"));
        assertThat(store.recent("acme", "c1", 10)).hasSize(3);
    }

    @Test
    void conversationsAndTenantsAreKeptApart() {
        InMemoryConversationStore store = new InMemoryConversationStore();
        store.append("acme", "c1", Role.USER, "acme c1");
        store.append("acme", "c2", Role.USER, "acme c2");
        store.append("globex", "c1", Role.USER, "globex c1");

        assertThat(store.recent("acme", "c1", 10)).containsExactly(new Turn(Role.USER, "acme c1"));
        assertThat(store.recent("globex", "c2", 10)).isEmpty();
    }

    @Test
    void theIndexerStoresEveryPieceAndCanRunAgainWithoutDuplicates() {
        InMemoryVectorStore store = new InMemoryVectorStore();
        Map<String, String> articles = Map.of("a", "# A\n\nOne.\n\nTwo.", "b", "# B\n\nOnly.");

        assertThat(Indexer.index("acme", articles, 4, new ToyEmbedder(), store)).isEqualTo(3);
        Indexer.index("acme", articles, 4, new ToyEmbedder(), store);
        assertThat(store.count("acme")).isEqualTo(3);
    }
}
