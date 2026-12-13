package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class ObsSettingsTest {

    @Test
    void missingPropertiesTakeTheDefaults() {
        ObsSettings s = ObsSettings.defaults();

        assertThat(s.window()).isEqualTo(50);
        assertThat(s.sampleEvery()).isEqualTo(10);
        assertThat(s.thresholds().maxBadRate()).isEqualTo(0.10);
        assertThat(s.thresholds().minRuns()).isEqualTo(20);
        assertThat(s.rates().inPer1k()).isEqualTo(0.0);
    }

    @Test
    void thePropertiesOverrideTheDefaults() {
        Map<String, String> p = Map.of("obs.window", "5", "obs.max-p95-ms", "1500", "obs.price-in-per-1k", "0.25", "obs.max-model-fail-rate", " 0.2 ");

        ObsSettings s = ObsSettings.from(p::get);

        assertThat(s.window()).isEqualTo(5);
        assertThat(s.thresholds().maxP95Millis()).isEqualTo(1500L);
        assertThat(s.rates().inPer1k()).isEqualTo(0.25);
        assertThat(s.thresholds().maxModelFailRate()).isEqualTo(0.2);
    }

    @Test
    void aValueThatIsNotANumberNamesTheProperty() {
        assertThatThrownBy(() -> ObsSettings.from(Map.of("obs.window", "ten")::get)).hasMessageContaining("obs.window must be a number");
    }
}
