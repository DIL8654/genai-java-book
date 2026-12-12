package dev.handsonai.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class IngestTest {

    private static final String RECIPE = "toy;chars=200;overlap=0";
    private final Embedder embedder = new ToyEmbedder();
    private final InMemoryVectorStore store = new InMemoryVectorStore();

    private Ingest.Report run(String tenant, Doc... docs) {
        return Ingest.run(tenant, List.of(docs), RECIPE, 200, 0, embedder, store);
    }

    private static Doc md(String name, String text) {
        return Loaders.fromText(name, text);
    }

    @Test
    void theFirstRunAddsEveryDocument() {
        Ingest.Report report = run("acme", md("a.md", "# A\n\nInvoice problem."), md("b.md", "# B\n\nPassword reset."));

        assertThat(report.added()).containsExactly("a.md", "b.md");
        assertThat(report.updated()).isEmpty();
        assertThat(store.count("acme")).isEqualTo(2);
    }

    @Test
    void runningAgainWithNothingChangedDoesNothing() {
        Doc a = md("a.md", "# A\n\nInvoice problem.");
        run("acme", a);

        Ingest.Report again = run("acme", a);

        assertThat(again.unchanged()).containsExactly("a.md");
        assertThat(again.added()).isEmpty();
        assertThat(again.updated()).isEmpty();
        assertThat(store.count("acme")).isEqualTo(1);
    }

    @Test
    void aChangedDocumentReplacesItsPiecesAndLeavesNoStaleOnes() {
        String longText = "# A\n\n" + "Invoice problem one. ".repeat(30) + "\n\n" + "Invoice problem two. ".repeat(30);
        run("acme", md("a.md", longText));
        int before = store.count("acme");

        Ingest.Report report = run("acme", md("a.md", "# A\n\nShort now."));

        assertThat(before).isGreaterThan(1);
        assertThat(report.updated()).containsExactly("a.md");
        assertThat(store.count("acme")).isEqualTo(1);
        assertThat(store.search("acme", embedder.embedQuery("invoice"), 10, null).getFirst().chunk().text()).isEqualTo("Short now.");
    }

    @Test
    void aDocumentThatIsGoneIsRemoved() {
        run("acme", md("a.md", "# A\n\nOne."), md("b.md", "# B\n\nTwo."));

        Ingest.Report report = run("acme", md("a.md", "# A\n\nOne."));

        assertThat(report.removed()).containsExactly("b.md");
        assertThat(store.sources("acme")).containsExactly("a.md");
        assertThat(store.count("acme")).isEqualTo(1);
    }

    @Test
    void aNewRecipeIndexesEverythingAgain() {
        Doc a = md("a.md", "# A\n\nOne.");
        run("acme", a);

        Ingest.Report report = Ingest.run("acme", List.of(a), "toy;chars=400;overlap=0", 400, 0, embedder, store);

        assertThat(report.updated()).containsExactly("a.md");
    }

    @Test
    void ifTheModelFailsTheOldPiecesAreStillThere() {
        run("acme", md("a.md", "# A\n\nOld text."));
        Embedder broken = new Embedder() {
            public float[] embedDocument(String text) {
                throw new IllegalStateException("model is down");
            }

            public float[] embedQuery(String text) {
                return embedder.embedQuery(text);
            }

            public int dimension() {
                return embedder.dimension();
            }
        };

        assertThatThrownBy(() -> Ingest.run("acme", List.of(md("a.md", "# A\n\nNew text.")), RECIPE, 200, 0, broken, store))
                .hasMessageContaining("model is down");

        assertThat(store.search("acme", embedder.embedQuery("text"), 5, null).getFirst().chunk().text()).isEqualTo("Old text.");
    }

    @Test
    void tenantsAreIndexedSeparately() {
        run("acme", md("a.md", "# A\n\nOne."));
        run("globex", md("g.md", "# G\n\nTwo."), md("h.md", "# H\n\nThree."));

        assertThat(store.sources("acme")).containsExactly("a.md");
        assertThat(store.sources("globex")).containsExactly("g.md", "h.md");
        run("acme");
        assertThat(store.count("globex")).isEqualTo(2);
    }

    @Test
    void theProductFilterKeepsThatProductAndGeneralPieces() {
        run("acme",
                md("c.md", "---\nproduct: cloud\n---\n# C\n\nPassword reset by email."),
                md("o.md", "---\nproduct: onprem\n---\n# O\n\nPassword reset by command."),
                md("g.md", "---\nproduct: general\n---\n# G\n\nPassword rules for all."));
        float[] q = embedder.embedQuery("password reset");

        assertThat(store.search("acme", q, 10, "onprem")).extracting(h -> h.chunk().source()).containsExactlyInAnyOrder("o.md", "g.md");
        assertThat(store.search("acme", q, 10, "cloud")).extracting(h -> h.chunk().source()).containsExactlyInAnyOrder("c.md", "g.md");
        assertThat(store.search("acme", q, 10, null)).hasSize(3);
    }
}
