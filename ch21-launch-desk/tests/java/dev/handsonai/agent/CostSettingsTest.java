package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class CostSettingsTest {

    @Test
    void theCacheAndTheCascadeAreOffByDefault() {
        CostSettings s = CostSettings.defaults();
        assertThat(s.cache()).isFalse();
        assertThat(s.cascade()).isFalse();
        assertThat(s.ttlSeconds()).isEqualTo(3600L);
        assertThat(s.maxEntries()).isEqualTo(200);
    }

    @Test
    void valuesAreRead() {
        CostSettings s = CostSettings.from(Map.of("cost.cache", "ON", "cost.cache-ttl-seconds", "60", "cost.cache-max-entries", "5", "cost.large-model", " gemma3:12b ")::get);
        assertThat(s.cache()).isTrue();
        assertThat(s.ttlSeconds()).isEqualTo(60L);
        assertThat(s.maxEntries()).isEqualTo(5);
        assertThat(s.largeModel()).isEqualTo("gemma3:12b");
        assertThat(s.cascade()).isTrue();
    }

    @Test
    void wrongValuesAreClearErrors() {
        assertThatThrownBy(() -> CostSettings.from(Map.of("cost.cache", "maybe")::get)).hasMessageContaining("on or off");
        assertThatThrownBy(() -> CostSettings.from(Map.of("cost.cache-ttl-seconds", "soon")::get)).hasMessageContaining("whole number");
        assertThatThrownBy(() -> CostSettings.from(Map.of("cost.cache-max-entries", "0")::get)).hasMessageContaining("1 or more");
    }
}
