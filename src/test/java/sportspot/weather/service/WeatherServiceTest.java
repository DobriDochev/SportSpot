package sportspot.weather.service;

import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.CacheManager;
import sportspot.weather.cache.WeatherCacheConfig;
import sportspot.weather.cache.WeatherCacheProperties;
import sportspot.weather.cache.WeatherForecastCache;
import sportspot.weather.exception.WeatherIntegrationException;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherForecastResult;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.model.WeatherStatus;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeatherServiceTest {

    @Mock
    private WeatherProvider weatherProvider;

    private AtomicLong nanos;
    private WeatherService weatherService;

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
        WeatherForecastCache forecastCache = new WeatherForecastCache(cacheManager, properties);
        this.weatherService = new WeatherService(weatherProvider, forecastCache);
    }

    @Test
    void getForecastWithFallback_usesCacheOnRepeatedRequestsAndRefreshesAfterTtl() {
        Instant t1 = Instant.parse("2026-06-07T18:00:00Z");
        WeatherForecast initial = new WeatherForecast(
                42.6977, 23.3219, Instant.now(),
                List.of(new WeatherHour(t1, 20.0, 2.0, 3.0, 0.0))
        );
        WeatherForecast refreshed = new WeatherForecast(
                42.6977, 23.3219, Instant.now(),
                List.of(new WeatherHour(t1, 22.0, 1.5, 2.5, 0.0))
        );

        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenReturn(initial)
                .thenReturn(refreshed);

        WeatherForecastResult first = weatherService.getForecastWithFallback(42.6977, 23.3219);
        WeatherForecastResult second = weatherService.getForecastWithFallback(42.6977, 23.3219);

        assertThat(first.status()).isEqualTo(WeatherStatus.AVAILABLE);
        assertThat(first.fromCache()).isFalse();
        assertThat(second.status()).isEqualTo(WeatherStatus.AVAILABLE);
        assertThat(second.fromCache()).isTrue();
        assertThat(second.forecast()).isEqualTo(initial);
        verify(weatherProvider, times(1)).fetchFiveDayHourlyForecast(42.6977, 23.3219);

        // Expire primary TTL -> fetches fresh forecast from Open-Meteo
        nanos.addAndGet(Duration.ofMinutes(31).toNanos());
        WeatherForecastResult third = weatherService.getForecastWithFallback(42.6977, 23.3219);

        assertThat(third.status()).isEqualTo(WeatherStatus.AVAILABLE);
        assertThat(third.fromCache()).isFalse();
        assertThat(third.forecast()).isEqualTo(refreshed);
        verify(weatherProvider, times(2)).fetchFiveDayHourlyForecast(42.6977, 23.3219);
    }

    @Test
    void getForecastWithFallback_temporaryOutageAfterTtl_returnsCachedFallback() {
        Instant t1 = Instant.parse("2026-06-07T18:00:00Z");
        WeatherForecast cached = new WeatherForecast(
                42.6977, 23.3219, Instant.now(),
                List.of(new WeatherHour(t1, 19.0, 2.5, 4.0, 0.0))
        );

        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenReturn(cached)
                .thenThrow(new WeatherIntegrationException("Open-Meteo timeout"));

        weatherService.getForecastWithFallback(42.6977, 23.3219);

        // Primary expires, Open-Meteo fails -> uses valid backup cache
        nanos.addAndGet(Duration.ofMinutes(31).toNanos());
        WeatherForecastResult fallbackResult = weatherService.getForecastWithFallback(42.6977, 23.3219);

        assertThat(fallbackResult.status()).isEqualTo(WeatherStatus.CACHED_FALLBACK);
        assertThat(fallbackResult.forecastAvailable()).isTrue();
        assertThat(fallbackResult.fromCache()).isTrue();
        assertThat(fallbackResult.message()).isNotBlank();
        assertThat(fallbackResult.forecast()).isEqualTo(cached);
    }

    @Test
    void getForecastWithFallback_completeOutageWithoutCache_returnsNeutralStatusAndMessage() {
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenThrow(new WeatherIntegrationException("Open-Meteo unreachable"));

        WeatherForecastResult result = weatherService.getForecastWithFallback(42.6977, 23.3219);

        assertThat(result.status()).isEqualTo(WeatherStatus.NEUTRAL);
        assertThat(result.forecastAvailable()).isFalse();
        assertThat(result.fromCache()).isFalse();
        assertThat(result.message()).contains("временно не е налична");
        assertThat(result.forecast().hours()).isEmpty();
    }

    @Test
    void getHourlyForecastWithFallback_filtersMatchingHoursAndHandlesOutageGracefully() {
        WeatherHour h18 = new WeatherHour(Instant.parse("2026-06-07T18:00:00Z"), 17.5, 2.5, 4.0, 0.0);
        WeatherHour h19 = new WeatherHour(Instant.parse("2026-06-07T19:00:00Z"), 16.0, 3.0, 5.0, 0.0);
        WeatherHour h20 = new WeatherHour(Instant.parse("2026-06-07T20:00:00Z"), 15.0, 3.5, 5.5, 0.0);
        WeatherForecast forecast = new WeatherForecast(
                42.6977, 23.3219, Instant.now(), List.of(h18, h19, h20));

        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219)).thenReturn(forecast);

        WeatherIntervalResult interval = weatherService.getHourlyForecastWithFallback(
                42.6977,
                23.3219,
                Instant.parse("2026-06-07T18:00:00Z"),
                Instant.parse("2026-06-07T20:00:00Z")
        );

        assertThat(interval.status()).isEqualTo(WeatherStatus.AVAILABLE);
        assertThat(interval.forecastAvailable()).isTrue();
        assertThat(interval.hours()).containsExactly(h18, h19);
    }

    @Test
    void getHourlyForecastWithFallback_apiDown_returnsNeutralWithoutThrowing() {
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenThrow(new WeatherIntegrationException("503 Service Unavailable"));

        WeatherIntervalResult interval = weatherService.getHourlyForecastWithFallback(
                42.6977,
                23.3219,
                Instant.parse("2026-06-07T18:00:00Z"),
                Instant.parse("2026-06-07T20:00:00Z")
        );

        assertThat(interval.status()).isEqualTo(WeatherStatus.NEUTRAL);
        assertThat(interval.forecastAvailable()).isFalse();
        assertThat(interval.message()).isNotBlank();
        assertThat(interval.hours()).isEmpty();
    }

    @Test
    void getFiveDayForecast_whenNoCacheAndApiDown_stillPropagatesWeatherIntegrationException() {
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenThrow(new WeatherIntegrationException("API down"));

        assertThatThrownBy(() -> weatherService.getFiveDayForecast(42.6977, 23.3219))
                .isInstanceOf(WeatherIntegrationException.class);
    }
}