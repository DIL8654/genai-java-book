package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ReleaseSettingsTest {

    @Test
    void theDefaultsAreStrict() {
        ReleaseSettings s = ReleaseSettings.defaults();
        assertThat(s.maxRegressions()).isEqualTo(0);
        assertThat(s.minPassRate()).isEqualTo(0.80);
        assertThat(s.maxDrop()).isEqualTo(0.05);
        assertThat(s.minCases()).isEqualTo(10);
    }

    @Test
    void valuesAreRead() {
        ReleaseSettings s = ReleaseSettings.from(Map.of("release.max-regressions", "2", "release.min-pass-rate", "0.9",
                "release.max-drop", "0.1", "release.min-cases", "25")::get);
        assertThat(s).isEqualTo(new ReleaseSettings(2, 0.9, 0.1, 25));
    }

    @Test
    void wrongValuesAreClearErrors() {
        assertThatThrownBy(() -> ReleaseSettings.from(Map.of("release.min-pass-rate", "80")::get)).hasMessageContaining("from 0 to 1");
        assertThatThrownBy(() -> ReleaseSettings.from(Map.of("release.max-drop", "lots")::get)).hasMessageContaining("from 0 to 1");
        assertThatThrownBy(() -> ReleaseSettings.from(Map.of("release.max-regressions", "-1")::get)).hasMessageContaining("0 or more");
        assertThatThrownBy(() -> ReleaseSettings.from(Map.of("release.min-cases", "0")::get)).hasMessageContaining("1 or more");
        assertThatThrownBy(() -> ReleaseSettings.from(Map.of("release.min-cases", "ten")::get)).hasMessageContaining("whole number");
    }
}
