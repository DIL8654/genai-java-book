package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ConfigCheckTest {

    @Test
    void secretsAreHiddenAndOtherValuesAreShown() {
        assertThat(ConfigCheck.shown("SEARCH_DB_PASSWORD", "hunter2")).isEqualTo("****");
        assertThat(ConfigCheck.shown("OPENAI_API_KEY", "sk-123")).isEqualTo("****");
        assertThat(ConfigCheck.shown("SERVICE_TOKEN", "t")).isEqualTo("****");
        assertThat(ConfigCheck.shown("SEARCH_DB_URL", "jdbc:postgresql://db/helpdesk")).isEqualTo("jdbc:postgresql://db/helpdesk");
    }

    @Test
    void aValueWithAPasswordInsideIsHiddenWhateverItsName() {
        assertThat(ConfigCheck.shown("SEARCH_DB", "Host=db;Username=u;Password=hunter2")).isEqualTo("****");
    }

    @Test
    void aMissingValueIsSaidSoAndNeverStars() {
        assertThat(ConfigCheck.shown("SEARCH_DB_PASSWORD", null)).isEqualTo("(not set)");
        assertThat(ConfigCheck.shown("SEARCH_DB_PASSWORD", "  ")).isEqualTo("(not set)");
    }

    @Test
    void goodSettingsGiveOneOkLineForEachGroup() {
        String text = ConfigCheck.render(k -> null, new LinkedHashMap<>());
        assertThat(text).contains("ok    observability").contains("ok    guard").contains("ok    cost").contains("ok    release");
        assertThat(text).endsWith("RESULT: ok\n");
    }

    @Test
    void aBadSettingIsOneFailLineAndTheOthersStillRun() {
        String text = ConfigCheck.render(Map.of("guard.mode", "loud", "release.min-cases", "0")::get, new LinkedHashMap<>());
        assertThat(text).contains("FAIL  guard").contains("FAIL  release").contains("ok    cost");
        assertThat(text).endsWith("RESULT: 2 problem(s)\n");
    }

    @Test
    void theEnvironmentValuesAreListedWithSecretsHidden() {
        Map<String, String> env = new LinkedHashMap<>();
        env.put("SEARCH_DB_USER", "helpdesk");
        env.put("SEARCH_DB_PASSWORD", "hunter2");
        String text = ConfigCheck.render(k -> null, env);
        assertThat(text).contains("helpdesk").contains("****");
        assertThat(text.contains("hunter2")).isFalse();
    }

    @Test
    void theVersionLineHasDefaults() {
        assertThat(ConfigCheck.version(null, null)).isEqualTo("ship-desk dev commit unknown\n");
        assertThat(ConfigCheck.version(" 1.2.0 ", "abc123")).isEqualTo("ship-desk 1.2.0 commit abc123\n");
    }
}
