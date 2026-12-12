package dev.handsonai.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PdfCleanerTest {

    private static final List<String> PAGES = List.of(
            "Security Overview Confidential\n1. Data protection\nWe store data in the Euro-\npean Economic Area.\nAll data is encrypted.\nAcme AS, Oslo Page 1 of 3\n",
            "Security Overview Confidential\n2. Retention\nTickets are kept for 24 months.\nAcme AS, Oslo Page 2 of 3\n",
            "Security Overview Confidential\n3. Backups\nBackups run every night.\nAcme AS, Oslo Page 3 of 3\n");

    @Test
    void headersAndFootersThatRepeatOnMostPagesAreRemoved() {
        List<String> cleaned = PdfCleaner.dropRepeatedLines(PAGES);

        assertThat(cleaned).hasSize(3);
        String all = String.join("\n", cleaned);
        assertThat(all).doesNotContain("Confidential").doesNotContain("Acme AS").doesNotContain("Page 2 of 3");
        assertThat(all).contains("1. Data protection").contains("Tickets are kept for 24 months.");
    }

    @Test
    void aLineThatAppearsOnOnlyOnePageIsKept() {
        List<String> cleaned = PdfCleaner.dropRepeatedLines(List.of("Header\nOnly here\n", "Header\nOther\n", "Header\nMore\n"));

        assertThat(cleaned.getFirst()).contains("Only here").doesNotContain("Header");
    }

    @Test
    void aLineRepeatedTwiceOnOnePageDoesNotCountAsAHeader() {
        List<String> cleaned = PdfCleaner.dropRepeatedLines(List.of("Note\nNote\nBody one\n", "Body two\n", "Body three\n"));

        assertThat(cleaned.getFirst()).contains("Note");
    }

    @Test
    void aSinglePageKeepsEverything() {
        assertThat(PdfCleaner.dropRepeatedLines(List.of("A\nA\nB\n")).getFirst()).isEqualTo("A\nA\nB\n");
    }

    @Test
    void cleanJoinsSplitWordsAndWrappedLines() {
        String text = PdfCleaner.clean(PAGES);

        assertThat(text).contains("We store data in the European Economic Area. All data is encrypted.");
        assertThat(text).doesNotContain("Euro-");
    }

    @Test
    void cleanKeepsBlankLinesAsParagraphBreaks() {
        String text = PdfCleaner.clean(List.of("First line\nsecond line\n\nNew paragraph\n"));

        assertThat(text).isEqualTo("First line second line\n\nNew paragraph");
    }

    @Test
    void aRealHyphenBeforeACapitalLetterOrDigitIsKept() {
        assertThat(PdfCleaner.clean(List.of("Use SSO-\n101 codes and e-\nmail.\n"))).contains("SSO- 101").contains("email");
    }

    @Test
    void aPdfWithNoTextGivesNoSections() {
        assertThat(PdfCleaner.sections("scan.pdf", List.of("", "\n"))).isEmpty();
        assertThat(PdfCleaner.sections("a.pdf", PAGES)).hasSize(1);
    }
}
