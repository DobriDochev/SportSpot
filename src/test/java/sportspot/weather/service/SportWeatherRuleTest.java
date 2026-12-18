package sportspot.weather.service;

import org.junit.jupiter.api.Test;
import sportspot.weather.model.SportType;
import sportspot.weather.service.SportWeatherRule.PrecipitationThresholds;
import sportspot.weather.service.SportWeatherRule.TemperatureThresholds;
import sportspot.weather.service.SportWeatherRule.WindThresholds;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SportWeatherRuleTest {

    @Test
    void registry_allThreeSportsHaveWeightsSummingExactlyToOne() {
        SportWeatherRuleRegistry registry = new SportWeatherRuleRegistry();

        for (SportType sport : SportType.values()) {
            SportWeatherRule rule = registry.getRule(sport);
            BigDecimal sum = rule.weightTemp()
                    .add(rule.weightWind())
                    .add(rule.weightPrecipitation());
            assertThat(sum).isEqualByComparingTo(BigDecimal.ONE);
        }
    }

    @Test
    void ruleConstructor_weightsNotSummingToOne_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> new SportWeatherRule(
                SportType.TABLE_TENNIS,
                new BigDecimal("0.3"),
                new BigDecimal("0.5"),
                new BigDecimal("0.3"),
                new TemperatureThresholds(14.0, 18.0, 24.0, 28.0),
                new WindThresholds(2.0, 4.0, 6.0),
                new PrecipitationThresholds(0.0, 0.0, false)
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("1.0");
    }

    @Test
    void ruleConstructor_negativeWeight_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> new SportWeatherRule(
                SportType.BASKETBALL,
                new BigDecimal("-0.1"),
                new BigDecimal("0.6"),
                new BigDecimal("0.5"),
                new TemperatureThresholds(10.0, 10.0, 32.0, 32.0),
                new WindThresholds(4.0, 7.0, null),
                new PrecipitationThresholds(0.0, 0.0, false)
        )).isInstanceOf(IllegalArgumentException.class);
    }
}