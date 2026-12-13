package dev.handsonai.answer;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class SqlAndSamplesTest {

    private static final Path SAMPLES = Path.of("..", "samples");

    @Test
    void theSearchFiltersByTenantInTheSameStatementAsTheRanking() {
        String sql = Sql.SEARCH.replaceAll("\\s+", " ");

        assertThat(sql).contains("WHERE tenant = ?");
        assertThat(sql.indexOf("WHERE tenant = ?")).isLessThan(sql.indexOf("ORDER BY embedding <=>"));
        assertThat(sql).contains("product IN (?, 'general')");
    }

    @Test
    void everySourceStatementIsScopedByTenant() {
        assertThat(Sql.SOURCE_HASH).contains("tenant = ?");
        assertThat(Sql.LIST_SOURCES).contains("tenant = ?");
        assertThat(Sql.DELETE_SOURCE_CHUNKS).contains("tenant = ?").contains("source = ?");
        assertThat(Sql.DELETE_SOURCE).contains("tenant = ?").contains("source = ?");
    }

    @Test
    void theSchemaHasTheSourcesTableAndTheVectorSize() {
        String schema = Sql.schema(768);

        assertThat(schema).contains("vector(768)").contains("helpdesk.sources").contains("PRIMARY KEY (tenant, source)");
        assertThat(Sql.schema(5)).contains("vector(5)");
    }

    @Test
    void theInboxFoldersForATenantAreTheSharedOnesPlusItsOwn() throws IOException {
        List<String> acme = Loaders.files(SAMPLES, "acme").stream().map(p -> p.getFileName().toString()).toList();
        List<String> globex = Loaders.files(SAMPLES, "globex").stream().map(p -> p.getFileName().toString()).toList();

        assertThat(acme).contains("faq.json", "security-overview.pdf", "export-limits.md").doesNotContain("globex-custom-domain.md");
        assertThat(globex).contains("globex-custom-domain.md", "faq.json");
        assertThat(globex.size()).isEqualTo(acme.size() + 1);
    }

    @Test
    void theSampleMarkdownAndJsonFilesLoad() throws IOException {
        Doc export = Loaders.load(SAMPLES.resolve("inbox/export-limits.md"));
        Doc faq = Loaders.load(SAMPLES.resolve("inbox/faq.json"));

        assertThat(export.sections()).extracting(Section::title)
                .contains("Export your data and its limits > Limits", "Export your data and its limits > Timing");
        assertThat(faq.sections()).hasSize(6);
        assertThat(faq.sections()).extracting(Section::product).contains("cloud", "onprem", "general");
    }

    @Test
    void theSamplePdfExists() throws IOException {
        Path pdf = SAMPLES.resolve("inbox/security-overview.pdf");

        assertThat(Files.size(pdf)).isGreaterThan(500);
        assertThat(Files.readString(pdf, java.nio.charset.StandardCharsets.ISO_8859_1)).startsWith("%PDF-");
    }

    /** The text that PDFBox returns for the sample PDF, page by page (checked with pdftotext). */
    @Test
    void theSamplePdfTextCleansUpTheWayTheChapterSays() {
        List<String> pages = List.of(
                "Fjordline Security Overview Confidential\n1. Data protection\nFjordline stores customer data in data centres inside the Euro-\npean Economic Area. All data is encrypted in transit with TLS and\nencrypted at rest with AES-256.\nFjordline AS, Oslo Page 1 of 3\n",
                "Fjordline Security Overview Confidential\n2. Retention and deletion\nTickets and conversations are kept for 24 months after they are\nclosed.\nFjordline AS, Oslo Page 2 of 3\n",
                "Fjordline Security Overview Confidential\n3. Availability and backups\nBackups run every night.\nFjordline AS, Oslo Page 3 of 3\n");

        String text = PdfCleaner.clean(pages);

        assertThat(text).contains("inside the European Economic Area. All data").doesNotContain("Confidential").doesNotContain("Page 1 of 3");
        assertThat(text).contains("kept for 24 months after they are closed.");
    }

    @Test
    void theSystemPromptAsksForLabelsAndForTheNotFoundSentence() throws IOException {
        String system = Files.readString(SAMPLES.resolve("system.txt"));

        assertThat(system).contains("[S1]").contains(AnswerFlow.NOT_FOUND_TEXT);
    }

    @Test
    void theSampleQuestionsParseAndCoverAnsweredAndNotFoundCases() throws IOException {
        List<Checks.Question> questions = Checks.parse(Files.readString(SAMPLES.resolve("questions.txt")));

        assertThat(questions.size()).isGreaterThan(5);
        assertThat(questions.stream().anyMatch(Checks.Question::expectsNotFound)).isTrue();
        assertThat(questions.stream().anyMatch(q -> !q.expectsNotFound())).isTrue();
        assertThat(questions.stream().map(Checks.Question::tenant).distinct().toList()).containsExactlyInAnyOrder("acme", "globex");
        for (Checks.Question q : questions) {
            for (String file : q.expectedFiles()) {
                String folder = q.tenant().equals("globex") ? "inbox-globex" : "inbox";
                assertThat(Files.exists(SAMPLES.resolve("inbox").resolve(file)) || Files.exists(SAMPLES.resolve(folder).resolve(file))).isTrue();
            }
        }
    }
}
