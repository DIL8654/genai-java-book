package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TenantLimitsTest {

    @Test
    void theDefaultsAreAModerateRateAndNoDailyLimit() {
        TenantLimits l = TenantLimits.defaults();
        assertThat(l.ratePerMinute()).isEqualTo(30);
        assertThat(l.burst()).isEqualTo(5);
        assertThat(l.dailyTokens()).isEqualTo(0L);
        assertThat(l.zone()).isEqualTo(ZoneId.of("UTC"));
        assertThat(l.dailyLimit("acme")).isEqualTo(0L);
    }

    @Test
    void valuesAndOverridesAreRead() {
        TenantLimits l = TenantLimits.from(Map.of("tenant.rate-per-minute", "60", "tenant.burst", "10", "tenant.daily-tokens", "1000",
                "tenant.daily-tokens-overrides", "acme=5000, globex=0", "tenant.zone", "Europe/Oslo")::get);
        assertThat(l.ratePerMinute()).isEqualTo(60);
        assertThat(l.burst()).isEqualTo(10);
        assertThat(l.dailyLimit("acme")).isEqualTo(5000L);
        assertThat(l.dailyLimit("globex")).isEqualTo(0L);
        assertThat(l.dailyLimit("initech")).isEqualTo(1000L);
        assertThat(l.zone()).isEqualTo(ZoneId.of("Europe/Oslo"));
    }

    @Test
    void wrongValuesAreClearErrors() {
        assertThatThrownBy(() -> TenantLimits.from(Map.of("tenant.rate-per-minute", "0")::get)).hasMessageContaining("1 or more");
        assertThatThrownBy(() -> TenantLimits.from(Map.of("tenant.burst", "many")::get)).hasMessageContaining("whole number");
        assertThatThrownBy(() -> TenantLimits.from(Map.of("tenant.daily-tokens", "-5")::get)).hasMessageContaining("0 or more");
        assertThatThrownBy(() -> TenantLimits.from(Map.of("tenant.daily-tokens-overrides", "acme")::get)).hasMessageContaining("acme=200000");
        assertThatThrownBy(() -> TenantLimits.from(Map.of("tenant.daily-tokens-overrides", "acme=lots")::get)).hasMessageContaining("not a whole number");
        assertThatThrownBy(() -> TenantLimits.from(Map.of("tenant.zone", "Mars/Base")::get)).hasMessageContaining("time zone");
    }
}
