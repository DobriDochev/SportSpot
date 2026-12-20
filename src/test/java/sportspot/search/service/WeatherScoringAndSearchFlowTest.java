package sportspot.search.service;

import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.CacheManager;
import sportspot.booking.CalendarEntryRepository;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.repository.SportRepository;
import sportspot.search.dto.FacilityAvailabilityStatus;
import sportspot.search.dto.SearchFacilityResult;
import sportspot.search.dto.SearchRequest;
import sportspot.search.dto.SearchResponse;
import sportspot.weather.cache.WeatherCacheConfig;
import sportspot.weather.cache.WeatherCacheProperties;
import sportspot.weather.cache.WeatherForecastCache;
import sportspot.weather.exception.WeatherIntegrationException;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherForecast;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.service.SportWeatherRuleRegistry;
import sportspot.weather.service.WeatherFallbackPolicy;
import sportspot.weather.service.WeatherProvider;
import sportspot.weather.service.WeatherScoringService;
import sportspot.weather.service.WeatherService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WeatherScoringAndSearchFlowTest {

    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    private static final Instant FIXED_NOW = ZonedDateTime.of(2026, 11, 22, 10, 0, 0, 0, SOFIA).toInstant();
    private static final LocalDate TOMORROW = LocalDate.of(2026, 11, 23);

    @Mock
    private WeatherProvider weatherProvider;

    @Mock
    private FacilityRepository facilityRepository;

    @Mock
    private SportRepository sportRepository;

    @Mock
    private CalendarEntryRepository calendarEntryRepository;

    private AtomicLong nanos;
    private SearchService searchService;

    @BeforeEach
    void setUp() {
        this.nanos = new AtomicLong(0L);
        Ticker fakeTicker = nanos::get;

        WeatherCacheProperties cacheProperties = new WeatherCacheProperties(
                Duration.ofMinutes(30),
                Duration.ofHours(3),
                100,
                2
        );
        CacheManager cacheManager = WeatherCacheConfig.buildCacheManager(cacheProperties, fakeTicker);
        WeatherForecastCache forecastCache = new WeatherForecastCache(cacheManager, cacheProperties);
        WeatherService weatherService = new WeatherService(weatherProvider, forecastCache);
        WeatherScoringService scoringService = new WeatherScoringService(
                new SportWeatherRuleRegistry(),
                new WeatherFallbackPolicy()
        );

        this.searchService = new SearchService(
                facilityRepository,
                sportRepository,
                calendarEntryRepository,
                weatherService,
                scoringService,
                new GeoLocationResolver(),
                new OpeningHoursEvaluator(),
                Clock.fixed(FIXED_NOW, SOFIA)
        );
    }

    @Test
    void kp04_completeWeatherProviderOutage_doesNotBreakScoringOrSearchAndReturnsNeutral() {
        Facility outdoorPublic = facility(
                UUID.randomUUID(), "Борисова градина", 42.6850, 23.3380, false, "PUBLIC");
        Facility managedIndoor = facility(
                UUID.randomUUID(), "Зала Арена", 42.6977, 23.3219, true, "MANAGED");

        when(facilityRepository.findActiveFacilities("TABLE_TENNIS", null))
                .thenReturn(List.of(outdoorPublic, managedIndoor));
        when(calendarEntryRepository.findOverlappingEntriesByFacilityIds(any(), any(), any()))
                .thenReturn(List.of());
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6850, 23.3380))
                .thenThrow(new WeatherIntegrationException("Open-Meteo connection timed out"));

        SearchResponse response = searchService.search(
                new SearchRequest("TABLE_TENNIS", TOMORROW, LocalTime.of(14, 0), 60, null, 42.6977, 23.3219));

        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.NEUTRAL);
        assertThat(response.lowestOutdoorScorePercent()).isNull();
        assertThat(response.indoorAlternativesRecommended()).isFalse();
        assertThat(response.weatherNotice()).contains("временно не е налична");

        SearchFacilityResult outdoorResult = response.results().stream()
                .filter(r -> r.facilityId().equals(outdoorPublic.getId()))
                .findFirst().orElseThrow();
        assertThat(outdoorResult.weatherStatus()).isEqualTo(SuitabilityStatus.NEUTRAL);
        assertThat(outdoorResult.weatherSuitabilityProven()).isFalse();
        assertThat(outdoorResult.availabilityStatus()).isEqualTo(FacilityAvailabilityStatus.COORDINATION_ONLY);

        SearchFacilityResult indoorResult = response.results().stream()
                .filter(r -> r.facilityId().equals(managedIndoor.getId()))
                .findFirst().orElseThrow();
        assertThat(indoorResult.availableForInterval()).isTrue();
        assertThat(indoorResult.availabilityStatus()).isEqualTo(FacilityAvailabilityStatus.AVAILABLE);
    }

    @Test
    void kp02_endToEnd_tableTennis32msWind_returns70PercentGreen() {
        Facility outdoor = facility(
                UUID.randomUUID(), "Южен парк маси", 42.6710, 23.3080, false, "PUBLIC");
        Instant slotStart = ZonedDateTime.of(TOMORROW, LocalTime.of(14, 0), SOFIA).toInstant();

        when(facilityRepository.findActiveFacilities("TABLE_TENNIS", null))
                .thenReturn(List.of(outdoor));
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6710, 23.3080))
                .thenReturn(new WeatherForecast(
                        42.6710, 23.3080, FIXED_NOW,
                        List.of(new WeatherHour(slotStart, 21.0, 3.2, 4.5, 0.0))
                ));

        SearchResponse response = searchService.search(
                new SearchRequest("TABLE_TENNIS", TOMORROW, LocalTime.of(14, 0), 60, null, 42.6977, 23.3219));

        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(response.lowestOutdoorScorePercent()).isEqualTo(70.0);
        assertThat(response.indoorAlternativesRecommended()).isFalse();
    }

    @Test
    void kp10_endToEnd_twoHourTableTennisWithSecondHourGustVeto_recommendsIndoorAlternatives() {
        Facility outdoor = facility(
                UUID.randomUUID(), "Открити маси", 42.6977, 23.3219, false, "PUBLIC");
        Facility indoorFree = facility(
                UUID.randomUUID(), "Закрита зала", 42.6950, 23.3200, true, "MANAGED");

        Instant hour1 = ZonedDateTime.of(TOMORROW, LocalTime.of(14, 0), SOFIA).toInstant();
        Instant hour2 = hour1.plusSeconds(3600);

        when(facilityRepository.findActiveFacilities("TABLE_TENNIS", null))
                .thenReturn(List.of(outdoor, indoorFree));
        when(calendarEntryRepository.findOverlappingEntriesByFacilityIds(any(), any(), any()))
                .thenReturn(List.of());
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenReturn(new WeatherForecast(
                        42.6977, 23.3219, FIXED_NOW,
                        List.of(
                                new WeatherHour(hour1, 21.0, 2.8, 4.0, 0.0), // 80% GREEN
                                new WeatherHour(hour2, 21.0, 1.5, 6.5, 0.0)  // 50% RED (gust veto)
                        )
                ));

        SearchResponse response = searchService.search(
                new SearchRequest("TABLE_TENNIS", TOMORROW, LocalTime.of(14, 0), 120, null, 42.6977, 23.3219));

        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.RED);
        assertThat(response.lowestOutdoorScorePercent()).isEqualTo(50.0);
        assertThat(response.indoorAlternativesRecommended()).isTrue();
        assertThat(response.indoorAlternatives())
                .extracting(SearchFacilityResult::facilityId)
                .containsExactly(indoorFree.getId());
    }

    @Test
    void temporaryOutageAfterCacheExpiry_usesFallbackCacheAndContinuesScoring() {
        Facility outdoor = facility(
                UUID.randomUUID(), "Открити маси", 42.6977, 23.3219, false, "PUBLIC");
        Instant hour1 = ZonedDateTime.of(TOMORROW, LocalTime.of(14, 0), SOFIA).toInstant();

        when(facilityRepository.findActiveFacilities("TABLE_TENNIS", null))
                .thenReturn(List.of(outdoor));
        when(weatherProvider.fetchFiveDayHourlyForecast(42.6977, 23.3219))
                .thenReturn(new WeatherForecast(
                        42.6977, 23.3219, FIXED_NOW,
                        List.of(new WeatherHour(hour1, 21.0, 2.0, 3.0, 0.0))
                ))
                .thenThrow(new WeatherIntegrationException("Temporary 503"));

        SearchRequest request = new SearchRequest(
                "TABLE_TENNIS", TOMORROW, LocalTime.of(14, 0), 60, null, 42.6977, 23.3219);

        SearchResponse initial = searchService.search(request);
        assertThat(initial.overallWeatherStatus()).isEqualTo(SuitabilityStatus.GREEN);

        // Expire primary 30m cache -> WeatherProvider fails -> fallback cache keeps scoring working
        nanos.addAndGet(Duration.ofMinutes(31).toNanos());
        SearchResponse duringOutage = searchService.search(request);

        assertThat(duringOutage.overallWeatherStatus()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(duringOutage.lowestOutdoorScorePercent()).isEqualTo(100.0);
    }

    private static Facility facility(
            UUID id,
            String name,
            double lat,
            double lon,
            boolean indoor,
            String managementType
    ) {
        return Facility.builder()
                .id(id)
                .name(name)
                .address("София")
                .latitude(lat)
                .longitude(lon)
                .indoor(indoor)
                .managementType(managementType)
                .maintenanceStatus("ACTIVE")
                .openingHoursByDay(OpeningHours.parse("08:00-22:00"))
                .active(true)
                .build();
    }
}