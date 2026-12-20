package sportspot.weather.service;

import org.springframework.stereotype.Component;
import sportspot.weather.model.SportType;
import sportspot.weather.service.SportWeatherRule.PrecipitationThresholds;
import sportspot.weather.service.SportWeatherRule.TemperatureThresholds;
import sportspot.weather.service.SportWeatherRule.WindThresholds;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

@Component
public class SportWeatherRuleRegistry {

    private final Map<SportType, SportWeatherRule> rules;

    public SportWeatherRuleRegistry() {
        EnumMap<SportType, SportWeatherRule> map = new EnumMap<>(SportType.class);

        map.put(SportType.TABLE_TENNIS, new SportWeatherRule(
                SportType.TABLE_TENNIS,
                new BigDecimal("0.2"),
                new BigDecimal("0.5"),
                new BigDecimal("0.3"),
                new TemperatureThresholds(14.0, 18.0, 24.0, 28.0),
                new WindThresholds(2.0, 4.0, 6.0),
                new PrecipitationThresholds(0.0, 0.0, false)
        ));

        map.put(SportType.MINI_FOOTBALL, new SportWeatherRule(
                SportType.MINI_FOOTBALL,
                new BigDecimal("0.3"),
                new BigDecimal("0.2"),
                new BigDecimal("0.5"),
                new TemperatureThresholds(5.0, 12.0, 25.0, 34.0),
                new WindThresholds(5.0, 10.0, null),
                new PrecipitationThresholds(0.0, 1.5, true)
        ));

        map.put(SportType.BASKETBALL, new SportWeatherRule(
                SportType.BASKETBALL,
                new BigDecimal("0.3"),
                new BigDecimal("0.3"),
                new BigDecimal("0.4"),
                new TemperatureThresholds(10.0, 10.0, 32.0, 32.0),
                new WindThresholds(4.0, 7.0, null),
                new PrecipitationThresholds(0.0, 0.0, false)
        ));

        this.rules = Map.copyOf(map);
    }

    public SportWeatherRule getRule(SportType sport) {
        Objects.requireNonNull(sport, "sport must not be null");
        SportWeatherRule rule = rules.get(sport);
        if (rule == null) {
            throw new IllegalArgumentException("No weather scoring rule configured for sport: " + sport);
        }
        return rule;
    }
}