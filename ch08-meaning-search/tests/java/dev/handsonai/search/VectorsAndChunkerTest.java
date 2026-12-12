package dev.handsonai.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class VectorsAndChunkerTest {

    @Test
    void cosineIsOneForTheSameDirectionWhateverTheLength() {
        assertThat(Vectors.cosine(new float[] {1, 2, 3}, new float[] {2, 4, 6})).isEqualTo(1.0);
    }

    @Test
    void cosineIsZeroForUnrelatedAndMinusOneForOpposite() {
        assertThat(Vectors.cosine(new float[] {1, 0}, new float[] {0, 1})).isEqualTo(0.0);
        assertThat(Vectors.cosine(new float[] {1, 0}, new float[] {-1, 0})).isEqualTo(-1.0);
    }

    @Test
    void cosineOfAZeroVectorIsZeroNotAnError() {
        assertThat(Vectors.cosine(new float[] {0, 0}, new float[] {1, 1})).isEqualTo(0.0);
    }

    @Test
    void vectorsOfDifferentSizesCannotBeCompared() {
        assertThatThrownBy(() -> Vectors.cosine(new float[] {1}, new float[] {1, 2}))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("different sizes");
    }

    @Test
    void theDatabaseLiteralUsesCommasAndDots() {
        assertThat(Vectors.toLiteral(new float[] {0.5f, -1f, 2.25f})).isEqualTo("[0.5,-1.0,2.25]");
    }

    @Test
    void joinsNeighbouringParagraphsUpToTheLimit() {
        String text = "# Title\n\nAAAA\n\nBBBB\n\nCCCC";
        List<Chunk> chunks = Chunker.split("doc", text, 11); // AAAA + BBBB = 10 chars fits, adding CCCC does not
        assertThat(chunks).extracting(Chunk::text).containsExactly("AAAA\n\nBBBB", "CCCC");
        assertThat(chunks).extracting(Chunk::index).containsExactly(0, 1);
    }

    @Test
    void everyPieceKeepsTheTitleAndEmbedsWithIt() {
        List<Chunk> chunks = Chunker.split("doc", "# Reset a password\n\nOne.\n\nTwo.", 3);
        assertThat(chunks).hasSize(2);
        assertThat(chunks).allSatisfy(c -> assertThat(c.title()).isEqualTo("Reset a password"));
        assertThat(chunks.get(1).embeddingInput()).isEqualTo("Reset a password\nTwo.");
    }

    @Test
    void aParagraphLongerThanTheLimitIsKeptWhole() {
        List<Chunk> chunks = Chunker.split("doc", "x".repeat(100), 10);
        assertThat(chunks).hasSize(1);
        assertThat(chunks.getFirst().text()).hasSize(100);
    }

    @Test
    void usesTheSourceNameWhenThereIsNoHeadingAndHandlesEmptyText() {
        assertThat(Chunker.split("notes", "Just text.", 100).getFirst().title()).isEqualTo("notes");
        assertThat(Chunker.split("empty", "  \n\n  ", 100)).isEmpty();
    }
}
