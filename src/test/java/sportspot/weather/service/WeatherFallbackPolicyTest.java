package sportspot.weather.service;

import org.junit.jupiter.api.Test;
import sportspot.weather.service.WeatherFallbackPolicy.ResolvedFactor;

import static org.assertj.core.api.Assertions.assertThat;

class WeatherFallbackPolicyTest {

    private final WeatherFallbackPolicy policy = new WeatherFallbackPolicy();

    @Test
    void resolveFactor_missingValue_returnsNeutral08Fallback() {
        ResolvedFactor resolved = policy.resolveFactor(null, temp -> 1.0);

        assertThat(resolved.value()).isEqualTo(0.8);
        assertThat(resolved.fallbackApplied()).isTrue();
    }

    @Test
    void resolveFactor_presentValue_appliesSportNormalizer() {
        ResolvedFactor resolved = policy.resolveFactor(21.0, temp -> 0.95);

        assertThat(resolved.value()).isEqualTo(0.95);
        assertThat(resolved.fallbackApplied()).isFalse();
    }
}