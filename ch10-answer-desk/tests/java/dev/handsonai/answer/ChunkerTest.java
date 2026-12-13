package dev.handsonai.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChunkerTest {

    private static Section section(String title, String text) {
        return new Section(title, text, "cloud");
    }

    @Test
    void joinsParagraphsUpToTheLimitAndStartsANewPiece() {
        String text = "aaaa aaaa.\n\nbbbb bbbb.\n\ncccc cccc.";

        List<Chunk> chunks = Chunker.split("a.md", List.of(section("T", text)), 25, 0);

        assertThat(chunks).extracting(Chunk::text).containsExactly("aaaa aaaa.\n\nbbbb bbbb.", "cccc cccc.");
    }

    @Test
    void everyPieceKeepsTheTitleTheProductAndTheSource() {
        List<Chunk> chunks = Chunker.split("a.md", List.of(section("Export > Limits", "One.\n\nTwo.\n\nThree.")), 6, 0);

        assertThat(chunks).hasSize(3);
        assertThat(chunks).allSatisfy(c -> {
            assertThat(c.title()).isEqualTo("Export > Limits");
            assertThat(c.product()).isEqualTo("cloud");
            assertThat(c.source()).isEqualTo("a.md");
        });
        assertThat(chunks.getFirst().embeddingInput()).startsWith("Export > Limits\n");
    }

    @Test
    void indexesRunStraightAcrossSections() {
        List<Chunk> chunks = Chunker.split("a.md", List.of(section("A", "one"), section("B", "two"), section("C", "three")), 100, 0);

        assertThat(chunks).extracting(Chunk::index).containsExactly(0, 1, 2);
        assertThat(chunks).extracting(Chunk::title).containsExactly("A", "B", "C");
    }

    @Test
    void aLongParagraphIsCutAtSentencesNeverInTheMiddleOfOne() {
        String text = "First sentence is here. Second sentence is here. Third sentence is here. Fourth sentence is here.";

        List<Chunk> chunks = Chunker.split("a.md", List.of(section("T", text)), 50, 0);

        assertThat(chunks.size()).isGreaterThan(1);
        assertThat(chunks).allSatisfy(c -> {
            assertThat(c.text().length()).isLessThanOrEqualTo(50);
            assertThat(c.text()).endsWith(".");
            assertThat(c.text()).startsWith(c.text().substring(0, 1).toUpperCase());
        });
        assertThat(String.join(" ", chunks.stream().map(Chunk::text).toList())).isEqualTo(text);
    }

    @Test
    void overlapRepeatsTheEndOfOnePieceAtTheStartOfTheNext() {
        String text = "Alpha one. Beta two. Gamma three. Delta four.";

        List<Chunk> chunks = Chunker.split("a.md", List.of(section("T", text)), 32, 12);

        assertThat(chunks.size()).isGreaterThan(1);
        for (int i = 1; i < chunks.size(); i++) {
            String lastSentenceOfPrevious = chunks.get(i - 1).text().substring(chunks.get(i - 1).text().lastIndexOf(". ") + 2);
            assertThat(chunks.get(i).text()).startsWith(lastSentenceOfPrevious);
        }
    }

    @Test
    void withoutOverlapNothingIsRepeated() {
        List<Chunk> chunks = Chunker.split("a.md", List.of(section("T", "Alpha one. Beta two. Gamma three. Delta four.")), 32, 0);

        assertThat(String.join(" ", chunks.stream().map(Chunk::text).toList())).isEqualTo("Alpha one. Beta two. Gamma three. Delta four.");
    }

    @Test
    void overlapIsDroppedWhenItWouldNotLeaveRoomForTheNextSentence() {
        List<Chunk> chunks = Chunker.split("a.md", List.of(section("T", "Short one. A much longer second sentence here.")), 30, 20);

        assertThat(chunks).extracting(Chunk::text).containsExactly("Short one.", "A much longer second sentence here.");
    }

    @Test
    void aSingleSentenceLongerThanTheLimitStaysWhole() {
        String sentence = "This one sentence is much longer than the limit of the piece size.";

        List<Chunk> chunks = Chunker.split("a.md", List.of(section("T", sentence)), 20, 0);

        assertThat(chunks).extracting(Chunk::text).containsExactly(sentence);
    }

    @Test
    void noSectionsGiveNoPieces() {
        assertThat(Chunker.split("a.md", List.of(), 100, 10)).isEmpty();
    }
}
