package sportspot.weather.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableCaching
@EnableConfigurationProperties(WeatherCacheProperties.class)
public class WeatherCacheConfig {

    public static final String PRIMARY_FORECAST_CACHE = "weatherForecast";
    public static final String FALLBACK_FORECAST_CACHE = "weatherForecastFallback";

    @Bean
    public CacheManager weatherCacheManager(WeatherCacheProperties properties) {
        return buildCacheManager(properties, Ticker.systemTicker());
    }

    public static CaffeineCacheManager buildCacheManager(WeatherCacheProperties properties, Ticker ticker) {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.registerCustomCache(
                PRIMARY_FORECAST_CACHE,
                Caffeine.newBuilder()
                        .maximumSize(properties.maxSize())
                        .expireAfterWrite(properties.ttl())
                        .recordStats()
                        .ticker(ticker)
                        .build()
        );
        cacheManager.registerCustomCache(
                FALLBACK_FORECAST_CACHE,
                Caffeine.newBuilder()
                        .maximumSize(properties.maxSize())
                        .expireAfterWrite(properties.fallbackTtl())
                        .recordStats()
                        .ticker(ticker)
                        .build()
        );
        return cacheManager;
    }
}