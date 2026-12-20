package sportspot.weather.cache;

import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class WeatherForecastCacheTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-06-07T10:00:00Z");

    private AtomicLong nanos;
    private WeatherForecastCache forecastCache;

    @BeforeEach
    void setUp() {
        this.nanos = new AtomicLong(0L);
        Ticker fakeTicker = nanos::get;

        WeatherCacheProperties properties = new WeatherCacheProperties(
                Duration.ofMinutes(30),
                Duration.ofHours(3),
                100,
                2
        );
        CacheManager cacheManager = WeatherCacheConfig.buildCacheManager(properties, fakeTicker);
        this.forecastCache = new WeatherForecastCache(
                cacheManager,
                properties,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void putAndGetFresh_matchesRoundedFacilityCoordinates() {
        WeatherForecast forecast = new WeatherForecast(
                42.6977, 23.3219, FIXED_NOW,
                List.of(new WeatherHour(FIXED_NOW, 20.0, 2.5, 4.0, 0.0))
        );

        forecastCache.put(42.6977, 23.3219, forecast);

        // Nearby coordinates rounding to 42.70, 23.32 hit the same cached forecast
        assertThat(forecastCache.getFresh(42.6991, 23.3204)).contains(forecast);
        assertThat(forecastCache.getFresh(42.6000, 23.3200)).isEmpty();
    }

    @Test
    void primaryExpiresAfterTtl_whileFallbackRemainsValidUntilFallbackTtl() {
        WeatherForecast forecast = new WeatherForecast(
                42.6977, 23.3219, FIXED_NOW,
                List.of(new WeatherHour(FIXED_NOW, 20.0, 2.5, 4.0, 0.0))
        );
        forecastCache.put(42.6977, 23.3219, forecast);

        // Advance 31 minutes -> primary cache (30m) expires, fallback (3h) remains valid
        nanos.addAndGet(Duration.ofMinutes(31).toNanos());
        assertThat(forecastCache.getFresh(42.6977, 23.3219)).isEmpty();
        assertThat(forecastCache.getFallback(42.6977, 23.3219)).contains(forecast);

        // Advance another 3 hours -> fallback also expires
        nanos.addAndGet(Duration.ofHours(3).toNanos());
        assertThat(forecastCache.getFallback(42.6977, 23.3219)).isEmpty();
    }
}