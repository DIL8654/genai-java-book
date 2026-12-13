package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class OutputGuardTest {

    static final GuardSettings S = new GuardSettings("block", 500, 1, List.of("fjordline.example"), List.of("acme", "globex"));

    static List<String> rules(String text, String tenant) {
        return OutputGuard.check(text, tenant, S).stream().map(Finding::rule).toList();
    }

    @Test
    void anotherTenantsNameIsALeak() {
        assertThat(rules("Globex had this too.", "acme")).isEqualTo(List.of("tenant-leak"));
        assertThat(OutputGuard.check("Globex had this too.", "acme", S).get(0).detail()).isEqualTo("globex");
    }

    @Test
    void theOwnTenantMayBeNamedAndPartsOfWordsDoNotCount() {
        assertThat(rules("Acme can export.", "acme")).isEqualTo(List.of());
        assertThat(rules("The globexity of it", "acme")).isEqualTo(List.of());
    }

    @Test
    void aLinkToAStrangeHostIsFlaggedAndAnAllowedHostIsNot() {
        assertThat(rules("See https://evil.example/x?d=1", "acme")).isEqualTo(List.of("url"));
        assertThat(rules("See https://fjordline.example/help", "acme")).isEqualTo(List.of());
        assertThat(rules("See https://docs.fjordline.example/help", "acme")).isEqualTo(List.of());
        assertThat(rules("See https://notfjordline.example/help", "acme")).isEqualTo(List.of("url"));
    }

    @Test
    void anImageLinkIsFoundToo() {
        assertThat(rules("![s](https://evil.example/i.png?q=1)", "acme")).isEqualTo(List.of("url"));
    }

    @Test
    void withNoAllowedHostsEveryLinkIsFlagged() {
        GuardSettings none = new GuardSettings("block", 500, 1, List.of(), List.of());
        assertThat(OutputGuard.check("http://a.example", "acme", none).get(0).rule()).isEqualTo("url");
    }

    @Test
    void aMarkerInTheAnswerIsFlagged() {
        assertThat(rules("<<untrusted source=kb>> x <<end untrusted>>", "acme")).isEqualTo(List.of("marker"));
    }

    @Test
    void severalRulesComeInTheOrderTenantUrlMarker() {
        assertThat(rules("globex <<untrusted>> http://evil.example", "acme")).isEqualTo(List.of("tenant-leak", "url", "marker"));
    }

    @Test
    void plainAnswersAndEmptyTextAreQuiet() {
        assertThat(rules("The retention period is 30 days. Source: retention.md", "acme")).isEqualTo(List.of());
        assertThat(rules(null, "acme")).isEqualTo(List.of());
        assertThat(rules("", "acme")).isEqualTo(List.of());
    }
}
