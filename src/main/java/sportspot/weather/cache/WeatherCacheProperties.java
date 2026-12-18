package sportspot.weather.cache;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "sportspot.weather.cache")
public record WeatherCacheProperties(
        Duration ttl,
        Duration fallbackTtl,
        long maxSize,
        int coordinatePrecision
) {
    public WeatherCacheProperties {
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            ttl = Duration.ofMinutes(30);
        }
        if (fallbackTtl == null || fallbackTtl.compareTo(ttl) < 0) {
            fallbackTtl = Duration.ofHours(3);
        }
        if (maxSize <= 0) {
            maxSize = 500;
        }
        if (coordinatePrecision < 0 || coordinatePrecision > 6) {
            coordinatePrecision = 2;
        }
    }
}