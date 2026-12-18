package sportspot.weather.cache;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import sportspot.weather.model.WeatherForecast;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

@Component
public class WeatherForecastCache {

    private final CacheManager cacheManager;
    private final WeatherCacheProperties properties;
    private final Clock clock;

    @Autowired
    public WeatherForecastCache(CacheManager cacheManager, WeatherCacheProperties properties) {
        this(cacheManager, properties, Clock.systemUTC());
    }

    WeatherForecastCache(CacheManager cacheManager, WeatherCacheProperties properties, Clock clock) {
        this.cacheManager = cacheManager;
        this.properties = properties;
        this.clock = clock;
    }

    public Optional<WeatherForecast> getFresh(double latitude, double longitude) {
        return getFromCache(WeatherCacheConfig.PRIMARY_FORECAST_CACHE, buildKey(latitude, longitude));
    }

    public Optional<WeatherForecast> getFallback(double latitude, double longitude) {
        return getFromCache(WeatherCacheConfig.FALLBACK_FORECAST_CACHE, buildKey(latitude, longitude));
    }

    public void put(double latitude, double longitude, WeatherForecast forecast) {
        WeatherCacheKey key = buildKey(latitude, longitude);
        putIntoCache(WeatherCacheConfig.PRIMARY_FORECAST_CACHE, key, forecast);
        putIntoCache(WeatherCacheConfig.FALLBACK_FORECAST_CACHE, key, forecast);
    }

    private WeatherCacheKey buildKey(double latitude, double longitude) {
        LocalDate todayUtc = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        return WeatherCacheKey.of(latitude, longitude, todayUtc, properties.coordinatePrecision());
    }

    private Optional<WeatherForecast> getFromCache(String cacheName, WeatherCacheKey key) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(cache.get(key, WeatherForecast.class));
    }

    private void putIntoCache(String cacheName, WeatherCacheKey key, WeatherForecast forecast) {
        Cache cache = cacheManager.getCache(cacheName);
        if (cache != null) {
            cache.put(key, forecast);
        }
    }
}