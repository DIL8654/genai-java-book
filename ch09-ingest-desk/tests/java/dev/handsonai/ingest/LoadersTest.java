package dev.handsonai.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LoadersTest {

    @Test
    void markdownSectionsUseTheHeadingPathAsTitle() {
        String md = "# Export\n\nIntro text.\n\n## Limits\n\nUp to 50,000 tasks.\n\n### Attachments\n\nNot in the ZIP.\n\n## Timing\n\nUnder a minute.";

        List<Section> sections = MarkdownLoader.sections("export.md", md);

        assertThat(sections).extracting(Section::title)
                .containsExactly("Export", "Export > Limits", "Export > Limits > Attachments", "Export > Timing");
        assertThat(sections.get(1).text()).isEqualTo("Up to 50,000 tasks.");
    }

    @Test
    void frontMatterSetsTheProductAndIsNotPartOfTheText() {
        List<Section> sections = MarkdownLoader.sections("a.md", "---\nproduct: onprem\n---\n# Title\n\nBody.");

        assertThat(sections).hasSize(1);
        assertThat(sections.getFirst().product()).isEqualTo("onprem");
        assertThat(sections.getFirst().text()).isEqualTo("Body.");
    }

    @Test
    void theProductIsGeneralWhenThereIsNoFrontMatter() {
        assertThat(MarkdownLoader.sections("a.md", "# T\n\nBody.").getFirst().product()).isEqualTo("general");
    }

    @Test
    void aHashInsideACodeBlockIsNotAHeading() {
        String md = "# Title\n\nRun this:\n\n```\n# not a heading\necho hi\n```";

        List<Section> sections = MarkdownLoader.sections("a.md", md);

        assertThat(sections).hasSize(1);
        assertThat(sections.getFirst().text()).contains("# not a heading");
    }

    @Test
    void textWithoutAnyHeadingUsesTheSourceNameAsTitle() {
        assertThat(MarkdownLoader.sections("notes.md", "Just a paragraph.").getFirst().title()).isEqualTo("notes.md");
    }

    @Test
    void emptyHeadingsAndEmptyFilesGiveNoSections() {
        assertThat(MarkdownLoader.sections("a.md", "# Only a title")).isEmpty();
        assertThat(MarkdownLoader.sections("a.md", "")).isEmpty();
    }

    @Test
    void jsonRecordsBecomeOneSectionEach() {
        String json = "[{\"question\":\"Q1?\",\"answer\":\"A1.\",\"product\":\"cloud\"},{\"question\":\"Q2?\",\"answer\":\"A2.\"}]";

        List<Section> sections = JsonLoader.sections("faq.json", json);

        assertThat(sections).extracting(Section::title).containsExactly("Q1?", "Q2?");
        assertThat(sections).extracting(Section::product).containsExactly("cloud", "general");
        assertThat(sections.get(1).text()).isEqualTo("A2.");
    }

    @Test
    void jsonProblemsAreReportedWithTheFileAndTheRecord() {
        assertThatThrownBy(() -> JsonLoader.sections("faq.json", "{\"a\": 1}")).hasMessageContaining("faq.json");
        assertThatThrownBy(() -> JsonLoader.sections("faq.json", "[{\"question\":\"Q?\"}]")).hasMessageContaining("record 1");
        assertThatThrownBy(() -> JsonLoader.sections("faq.json", "[{\"question\":")).hasMessageContaining("Bad JSON");
    }

    @Test
    void miniJsonReadsEscapesNestingAndNumbers() {
        Object value = MiniJson.parse("{\"a\": [1, 2.5, true, null], \"b\": \"x\\ny \\\"q\\\" \\u00e5\", \"c\": {}}");

        Map<?, ?> map = (Map<?, ?>) value;
        assertThat(map.get("a")).isEqualTo(java.util.Arrays.asList(1.0, 2.5, true, null));
        assertThat(map.get("b")).isEqualTo("x\ny \"q\" \u00e5");
        assertThat(map.get("c")).isEqualTo(Map.of());
    }

    @Test
    void theLoaderPicksTheFormatByExtensionAndHashesTheContent() {
        Doc md = Loaders.fromText("a.md", "# T\n\nBody.");
        Doc same = Loaders.fromText("b.md", "# T\n\nBody.");
        Doc other = Loaders.fromText("a.md", "# T\n\nBody changed.");

        assertThat(md.contentHash()).isEqualTo(same.contentHash());
        assertThat(md.contentHash()).isNotEqualTo(other.contentHash());
        assertThatThrownBy(() -> Loaders.fromText("a.docx", "x")).isInstanceOf(IllegalArgumentException.class);
    }
}
