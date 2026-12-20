package sportspot.weather.cache;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

public record WeatherCacheKey(
        double latitude,
        double longitude,
        LocalDate forecastDateUtc
) {
    public WeatherCacheKey {
        Objects.requireNonNull(forecastDateUtc, "forecastDateUtc must not be null");
    }

    public static WeatherCacheKey of(double latitude, double longitude, LocalDate forecastDateUtc, int precision) {
        return new WeatherCacheKey(
                round(latitude, precision),
                round(longitude, precision),
                forecastDateUtc
        );
    }

    private static double round(double value, int precision) {
        double rounded = BigDecimal.valueOf(value)
                .setScale(precision, RoundingMode.HALF_UP)
                .doubleValue();
        return rounded == 0.0 ? 0.0 : rounded;
    }
}