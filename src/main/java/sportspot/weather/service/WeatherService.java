package sportspot.weather.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import sportspot.weather.model.WeatherData;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import sportspot.weather.cache.WeatherForecastCache;
import sportspot.weather.exception.WeatherIntegrationException;
import sportspot.weather.model.WeatherForecastResult;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.model.WeatherStatus;

import java.util.Optional;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

@Service
public class WeatherService {

    private static final String API_KEY = System.getenv("WEATHER_API_KEY");
    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5/weather";

    private final WeatherProvider weatherProvider;
    private final RestClient legacyRestClient;

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    static final String CACHED_FALLBACK_MESSAGE =
            "Метеорологичната услуга временно не отговаря. Използват се последните валидни кеширани данни.";
    static final String NEUTRAL_UNAVAILABLE_MESSAGE =
            "Метеорологичната прогноза временно не е налична. Показват се обекти с неутрален статус, а резервациите и координацията работят нормално.";

    private final WeatherForecastCache forecastCache;

    @Autowired
    public WeatherService(WeatherProvider weatherProvider, WeatherForecastCache forecastCache) {
        this.weatherProvider = weatherProvider;
        this.legacyRestClient = RestClient.create();
        this.forecastCache = forecastCache;
    }

    public WeatherForecastResult getForecastWithFallback(double latitude, double longitude) {
        Optional<WeatherForecast> freshCached = forecastCache.getFresh(latitude, longitude);
        if (freshCached.isPresent()) {
            return new WeatherForecastResult(
                    WeatherStatus.AVAILABLE,
                    true,
                    true,
                    null,
                    freshCached.get()
            );
        }

        try {
            WeatherForecast fresh = weatherProvider.fetchFiveDayHourlyForecast(latitude, longitude);
            forecastCache.put(latitude, longitude, fresh);
            return new WeatherForecastResult(
                    WeatherStatus.AVAILABLE,
                    true,
                    false,
                    null,
                    fresh
            );
        } catch (WeatherIntegrationException ex) {
            log.warn("Open-Meteo unavailable for coords ({}, {}); checking fallback cache: {}",
                    latitude, longitude, ex.getMessage());

            Optional<WeatherForecast> staleCached = forecastCache.getFallback(latitude, longitude);
            if (staleCached.isPresent()) {
                return new WeatherForecastResult(
                        WeatherStatus.CACHED_FALLBACK,
                        true,
                        true,
                        CACHED_FALLBACK_MESSAGE,
                        staleCached.get()
                );
            }

            WeatherForecast emptyForecast = new WeatherForecast(latitude, longitude, Instant.now(), List.of());
            return new WeatherForecastResult(
                    WeatherStatus.NEUTRAL,
                    false,
                    false,
                    NEUTRAL_UNAVAILABLE_MESSAGE,
                    emptyForecast
            );
        }
    }

    public WeatherIntervalResult getHourlyForecastWithFallback(
            double latitude,
            double longitude,
            Instant startUtc,
            Instant endUtc
    ) {
        Objects.requireNonNull(startUtc, "startUtc must not be null");
        Objects.requireNonNull(endUtc, "endUtc must not be null");
        if (!endUtc.isAfter(startUtc)) {
            throw new IllegalArgumentException("endUtc must be after startUtc");
        }

        WeatherForecastResult result = getForecastWithFallback(latitude, longitude);
        if (!result.forecastAvailable()) {
            return new WeatherIntervalResult(
                    result.status(),
                    false,
                    false,
                    result.message(),
                    List.of()
            );
        }

        List<WeatherHour> matchingHours = filterHoursForInterval(result.forecast(), startUtc, endUtc);
        return new WeatherIntervalResult(
                result.status(),
                true,
                result.fromCache(),
                result.message(),
                matchingHours
        );
    }

    public WeatherForecast getFiveDayForecast(double latitude, double longitude) {
        WeatherForecastResult result = getForecastWithFallback(latitude, longitude);
        if (!result.forecastAvailable()) {
            throw new WeatherIntegrationException(
                    "Weather forecast unavailable for coords (" + latitude + ", " + longitude + ")");
        }
        return result.forecast();
    }

    public List<WeatherHour> getHourlyForecastForInterval(
            double latitude,
            double longitude,
            Instant startUtc,
            Instant endUtc
    ) {
        Objects.requireNonNull(startUtc, "startUtc must not be null");
        Objects.requireNonNull(endUtc, "endUtc must not be null");
        if (!endUtc.isAfter(startUtc)) {
            throw new IllegalArgumentException("endUtc must be after startUtc");
        }

        WeatherForecast forecast = getFiveDayForecast(latitude, longitude);
        return filterHoursForInterval(forecast, startUtc, endUtc);
    }

    private static List<WeatherHour> filterHoursForInterval(
            WeatherForecast forecast,
            Instant startUtc,
            Instant endUtc
    ) {
        Instant firstHour = startUtc.truncatedTo(ChronoUnit.HOURS);
        return forecast.hours().stream()
                .filter(hour -> !hour.timestampUtc().isBefore(firstHour)
                        && hour.timestampUtc().isBefore(endUtc))
                .toList();
    }

    // Legacy OpenWeatherMap method retained for WeatherController and existing test compatibility
    public WeatherData getWeatherData(final String city) {
        final OpenWeatherResponse response = legacyRestClient.get()
                .uri(BASE_URL + "?q={city}&appid={key}&units=metric", city, API_KEY)
                .retrieve()
                .body(OpenWeatherResponse.class);

        if (response == null) {
            throw new RuntimeException("Неуспешно извличане на данните за времето");
        }

        final double temp = response.main().temp();
        final double windKph = response.wind().speed() * 3.6;
        final boolean isRaining = response.weather().stream().anyMatch(w -> w.main().equalsIgnoreCase("Rain"));
        return new WeatherData(temp, windKph, isRaining);
    }

    private record OpenWeatherResponse(MainData main, WindData wind, List<WeatherDesc> weather) {}
    private record MainData(double temp) {}
    private record WindData(double speed) {}
    private record WeatherDesc(String main) {}
}
