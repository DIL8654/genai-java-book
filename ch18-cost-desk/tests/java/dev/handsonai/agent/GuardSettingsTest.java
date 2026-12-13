package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GuardSettingsTest {

    @Test
    void defaultsAreSafe() {
        GuardSettings s = GuardSettings.defaults();
        assertThat(s.mode()).isEqualTo("block");
        assertThat(s.blocks()).isTrue();
        assertThat(s.maxArgChars()).isEqualTo(500);
        assertThat(s.maxWrites()).isEqualTo(1);
        assertThat(s.allowedHosts()).isEqualTo(List.of());
        assertThat(s.tenants()).isEqualTo(List.of("acme", "globex"));
    }

    @Test
    void valuesAreReadAndListsAreTrimmed() {
        Map<String, String> m = Map.of("guard.mode", "WARN", "guard.max-arg-chars", "80", "guard.allowed-hosts", " a.example , b.example ,", "guard.tenants", "x");
        GuardSettings s = GuardSettings.from(m::get);
        assertThat(s.mode()).isEqualTo("warn");
        assertThat(s.blocks()).isFalse();
        assertThat(s.on()).isTrue();
        assertThat(s.maxArgChars()).isEqualTo(80);
        assertThat(s.allowedHosts()).isEqualTo(List.of("a.example", "b.example"));
        assertThat(s.tenants()).isEqualTo(List.of("x"));
    }

    @Test
    void offIsOff() {
        assertThat(GuardSettings.from(Map.of("guard.mode", "off")::get).on()).isFalse();
    }

    @Test
    void aWrongModeOrNumberIsAClearError() {
        assertThatThrownBy(() -> GuardSettings.from(Map.of("guard.mode", "maybe")::get)).hasMessageContaining("block, warn or off");
        assertThatThrownBy(() -> GuardSettings.from(Map.of("guard.max-arg-chars", "lots")::get)).hasMessageContaining("whole number");
    }
}
