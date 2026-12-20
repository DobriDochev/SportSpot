package sportspot.search.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sportspot.booking.CalendarEntry;
import sportspot.booking.CalendarEntryRepository;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.OpeningHours;
import sportspot.catalog.entity.Sport;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.repository.SportRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.search.dto.FacilityAvailabilityStatus;
import sportspot.search.dto.SearchFacilityResult;
import sportspot.search.dto.SearchRequest;
import sportspot.search.dto.SearchResponse;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.model.WeatherStatus;
import sportspot.weather.service.SportWeatherRuleRegistry;
import sportspot.weather.service.WeatherFallbackPolicy;
import sportspot.weather.service.WeatherScoringService;
import sportspot.weather.service.WeatherService;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SearchServiceTest {

    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");
    private static final Instant FIXED_NOW = ZonedDateTime.of(2026, 11, 22, 10, 0, 0, 0, SOFIA).toInstant();
    private static final LocalDate TOMORROW = LocalDate.of(2026, 11, 23);

    @Mock
    private FacilityRepository facilityRepository;

    @Mock
    private SportRepository sportRepository;

    @Mock
    private CalendarEntryRepository calendarEntryRepository;

    @Mock
    private WeatherService weatherService;

    private SearchService searchService;

    @BeforeEach
    void setUp() {
        WeatherScoringService scoringService = new WeatherScoringService(
                new SportWeatherRuleRegistry(),
                new WeatherFallbackPolicy()
        );
        searchService = new SearchService(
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
    void search_withIsoStartAt_resolvesWindowAndExecutesSearch() {
        Facility outdoor = facility(
                UUID.randomUUID(), "Южен парк", 42.6710, 23.3080, false, "PUBLIC", "ACTIVE", "08:00-22:00");
        Instant slotStart = ZonedDateTime.of(TOMORROW, LocalTime.of(14, 0), SOFIA).toInstant();

        when(facilityRepository.findActiveFacilities("TABLE_TENNIS", null))
                .thenReturn(List.of(outdoor));
        when(weatherService.getHourlyForecastWithFallback(eq(42.6710), eq(23.3080), any(), any()))
                .thenReturn(availableInterval(new WeatherHour(slotStart, 21.0, 1.5, 2.0, 0.0)));

        SearchRequest request = new SearchRequest(
                "TABLE_TENNIS", null, slotStart, null, null, 60, null, 42.6977, 23.3219);

        SearchResponse response = searchService.search(request);

        assertThat(response.startAtUtc()).isEqualTo(slotStart);
        assertThat(response.endAtUtc()).isEqualTo(slotStart.plusSeconds(3600));
        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.GREEN);
    }

    @Test
    void search_bothStartAtAndDateProvided_throwsBusinessRuleException() {
        Instant slotStart = ZonedDateTime.of(TOMORROW, LocalTime.of(14, 0), SOFIA).toInstant();
        SearchRequest request = new SearchRequest(
                "TABLE_TENNIS", null, slotStart, TOMORROW, LocalTime.of(14, 0), 60, null, null, null);

        assertThatThrownBy(() -> searchService.search(request))
                .isInstanceOf(BusinessRuleException.class);
    }
    
    @Test
    void search_exceedsFiveDayHorizon_throwsBusinessRuleException() {
        SearchRequest request = new SearchRequest(
                "TABLE_TENNIS",
                LocalDate.of(2026, 11, 28),
                LocalTime.of(14, 0),
                60,
                "Център",
                null,
                null
        );

        assertThatThrownBy(() -> searchService.search(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("5-дневния");
    }

    @Test
    void search_pastStartTime_throwsBusinessRuleException() {
        SearchRequest request = new SearchRequest(
                "MINI_FOOTBALL",
                LocalDate.of(2026, 11, 22),
                LocalTime.of(9, 0),
                60,
                null,
                42.6977,
                23.3219
        );

        assertThatThrownBy(() -> searchService.search(request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("бъдещето");
    }

    @Test
    void search_goodWeather_ranksAvailableOutdoorAndPublicByScoreAndProximity() {
        Facility outdoorFar = facility(
                UUID.randomUUID(), "Южен парк", 42.6710, 23.3080, false, "PUBLIC", "ACTIVE", "08:00-22:00");
        Facility outdoorNear = facility(
                UUID.randomUUID(), "Център Арена", 42.6980, 23.3220, false, "MANAGED", "ACTIVE", "08:00-22:00");
        Facility indoor = facility(
                UUID.randomUUID(), "Зала София", 42.6950, 23.3200, true, "MANAGED", "ACTIVE", "08:00-22:00");

        when(facilityRepository.findActiveFacilities("TABLE_TENNIS", null))
                .thenReturn(List.of(outdoorFar, outdoorNear, indoor));
        when(calendarEntryRepository.findOverlappingEntriesByFacilityIds(any(), any(), any()))
                .thenReturn(List.of());

        Instant slotStart = ZonedDateTime.of(TOMORROW, LocalTime.of(14, 0), SOFIA).toInstant();
        Instant slotHour2 = slotStart.plusSeconds(3600);

        when(weatherService.getHourlyForecastWithFallback(eq(42.6980), eq(23.3220), any(), any()))
                .thenReturn(availableInterval(
                        new WeatherHour(slotStart, 21.0, 1.5, 2.0, 0.0),
                        new WeatherHour(slotHour2, 21.0, 1.5, 2.0, 0.0)
                ));
        when(weatherService.getHourlyForecastWithFallback(eq(42.6710), eq(23.3080), any(), any()))
                .thenReturn(availableInterval(
                        new WeatherHour(slotStart, 21.0, 1.5, 2.0, 0.0),
                        new WeatherHour(slotHour2, 21.0, 3.2, 4.0, 0.0)
                ));

        SearchRequest request = new SearchRequest(
                "тенис на маса", TOMORROW, LocalTime.of(14, 0), 120, "Център", null, null);

        SearchResponse response = searchService.search(request);

        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.GREEN);
        assertThat(response.indoorAlternativesRecommended()).isFalse();
        assertThat(response.indoorAlternatives()).isEmpty();
        assertThat(response.results()).hasSize(3);

        SearchFacilityResult farResult = response.results().stream()
                .filter(r -> r.facilityId().equals(outdoorFar.getId()))
                .findFirst().orElseThrow();
        assertThat(farResult.weatherScorePercent()).isEqualTo(70.0);
        assertThat(farResult.coordinationOnly()).isTrue();
        assertThat(farResult.exclusiveReservationAvailable()).isFalse();
        assertThat(farResult.availabilityStatus()).isEqualTo(FacilityAvailabilityStatus.COORDINATION_ONLY);
    }

    @Test
    void search_badWeatherVeto_recommendsOnlyAvailableIndoorAlternatives() {
        Facility outdoor = facility(
                UUID.randomUUID(), "Открити кортове", 42.6977, 23.3219, false, "PUBLIC", "ACTIVE", "08:00-22:00");
        Facility indoorBooked = facility(
                UUID.randomUUID(), "Зала Заета", 42.6970, 23.3210, true, "MANAGED", "ACTIVE", "08:00-22:00");
        Facility indoorFree = facility(
                UUID.randomUUID(), "Зала Свободна", 42.6500, 23.3770, true, "MANAGED", "ACTIVE", "08:00-22:00");
        Facility indoorMaintenance = facility(
                UUID.randomUUID(), "Зала Ремонт", 42.6960, 23.3205, true, "MANAGED", "MAINTENANCE", "08:00-22:00");

        when(facilityRepository.findActiveFacilities("MINI_FOOTBALL", null))
                .thenReturn(List.of(outdoor, indoorBooked, indoorFree, indoorMaintenance));

        Instant slotStart = ZonedDateTime.of(TOMORROW, LocalTime.of(18, 0), SOFIA).toInstant();
        Instant slotEnd = slotStart.plusSeconds(3600);

        CalendarEntry confirmed = CalendarEntry.pendingBooking(
                indoorBooked.getId(), UUID.randomUUID(), slotStart, slotEnd, FIXED_NOW.plusSeconds(1800));
        confirmed.decide(sportspot.booking.BookingDecision.CONFIRMED);

        when(calendarEntryRepository.findOverlappingEntriesByFacilityIds(any(), any(), any()))
                .thenReturn(List.of(confirmed));

        when(weatherService.getHourlyForecastWithFallback(eq(42.6977), eq(23.3219), any(), any()))
                .thenReturn(availableInterval(new WeatherHour(slotStart, 18.0, 3.0, 4.0, 2.1)));

        SearchRequest request = new SearchRequest(
                "MINI_FOOTBALL", TOMORROW, LocalTime.of(18, 0), 60, "Център", null, null);

        SearchResponse response = searchService.search(request);

        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.RED);
        assertThat(response.lowestOutdoorScorePercent()).isEqualTo(50.0);
        assertThat(response.indoorAlternativesRecommended()).isTrue();
        assertThat(response.weatherNotice()).contains("Валежи");

        assertThat(response.indoorAlternatives())
                .extracting(SearchFacilityResult::facilityId)
                .containsExactly(indoorFree.getId());

        assertThat(response.results().get(0).facilityId()).isEqualTo(indoorFree.getId());

        SearchFacilityResult outdoorResult = response.results().stream()
                .filter(r -> r.facilityId().equals(outdoor.getId()))
                .findFirst().orElseThrow();
        assertThat(outdoorResult.weatherStatus()).isEqualTo(SuitabilityStatus.RED);
        assertThat(outdoorResult.riskFactors()).anyMatch(r -> r.contains("2.1"));
    }

    @Test
    void search_calendarChecks_expiredPendingDoesNotBlock_activeExternalBlockBlocks() {
        Facility f1 = facility(
                UUID.randomUUID(), "Зала Изтекъл Pending", 42.6977, 23.3219, true, "MANAGED", "ACTIVE", "08:00-22:00");
        Facility f2 = facility(
                UUID.randomUUID(), "Зала Телефонна Блокировка", 42.6977, 23.3219, true, "MANAGED", "ACTIVE", "08:00-22:00");
        Facility f3 = facility(
                UUID.randomUUID(), "Зала Затворена", 42.6977, 23.3219, true, "MANAGED", "ACTIVE", "08:00-17:00");

        when(facilityRepository.findActiveFacilities("BASKETBALL", null))
                .thenReturn(List.of(f1, f2, f3));

        Instant slotStart = ZonedDateTime.of(TOMORROW, LocalTime.of(18, 0), SOFIA).toInstant();
        Instant slotEnd = slotStart.plusSeconds(3600);

        CalendarEntry expiredPending = CalendarEntry.pendingBooking(
                f1.getId(), UUID.randomUUID(), slotStart, slotEnd, FIXED_NOW.minusSeconds(60));
        CalendarEntry externalBlock = CalendarEntry.externalBlock(
                f2.getId(), UUID.randomUUID(), slotStart, slotEnd, "Phone booking");

        when(calendarEntryRepository.findOverlappingEntriesByFacilityIds(any(), any(), any()))
                .thenReturn(List.of(expiredPending, externalBlock));

        SearchResponse response = searchService.search(
                new SearchRequest("BASKETBALL", TOMORROW, LocalTime.of(18, 0), 60, null, 42.6977, 23.3219));

        assertThat(response.results())
                .filteredOn(r -> r.facilityId().equals(f1.getId()))
                .singleElement()
                .satisfies(r -> assertThat(r.availableForInterval()).isTrue());

        assertThat(response.results())
                .filteredOn(r -> r.facilityId().equals(f2.getId()))
                .singleElement()
                .satisfies(r -> assertThat(r.availableForInterval()).isFalse());

        assertThat(response.results())
                .filteredOn(r -> r.facilityId().equals(f3.getId()))
                .singleElement()
                .satisfies(r -> {
                    assertThat(r.availableForInterval()).isFalse();
                    assertThat(r.availabilityNote()).contains("работно време");
                });
    }

    @Test
    void search_weatherApiUnavailable_returnsNeutralWithoutBlockingOrFalselyProvingSuitability() {
        Facility outdoor = facility(
                UUID.randomUUID(), "Квартална площадка", 42.6468, 23.3775, false, "PUBLIC", "ACTIVE", "08:00-22:00");
        outdoor.setAddress("ж.к. Младост 1, София");

        UUID sportId = UUID.randomUUID();
        when(sportRepository.findById(sportId))
                .thenReturn(Optional.of(Sport.builder().id(sportId).code("BASKETBALL").name("Баскетбол").build()));
        when(facilityRepository.findActiveFacilities("BASKETBALL", null))
                .thenReturn(List.of(outdoor));
        when(weatherService.getHourlyForecastWithFallback(anyDouble(), anyDouble(), any(), any()))
                .thenReturn(new WeatherIntervalResult(
                        WeatherStatus.NEUTRAL,
                        false,
                        false,
                        "Метеорологичната прогноза временно не е налична.",
                        List.of()
                ));

        SearchResponse response = searchService.search(
                new SearchRequest(null, sportId, TOMORROW, LocalTime.of(16, 0), 60, "Младост", null, null));

        assertThat(response.overallWeatherStatus()).isEqualTo(SuitabilityStatus.NEUTRAL);
        assertThat(response.indoorAlternativesRecommended()).isFalse();
        assertThat(response.weatherNotice()).contains("не е налична");
        assertThat(response.results()).singleElement().satisfies(r -> {
            assertThat(r.weatherStatus()).isEqualTo(SuitabilityStatus.NEUTRAL);
            assertThat(r.weatherScorePercent()).isNull();
            assertThat(r.weatherSuitabilityProven()).isFalse();
            assertThat(r.coordinationOnly()).isTrue();
            assertThat(r.matchesDistrict()).isTrue();
            assertThat(r.distanceKm()).isZero();
        });
    }

    private static Facility facility(
            UUID id,
            String name,
            double lat,
            double lon,
            boolean indoor,
            String managementType,
            String maintenanceStatus,
            String openingHours
    ) {
        return Facility.builder()
                .id(id)
                .name(name)
                .address("София")
                .latitude(lat)
                .longitude(lon)
                .indoor(indoor)
                .managementType(managementType)
                .maintenanceStatus(maintenanceStatus)
                .openingHoursByDay(OpeningHours.parse(openingHours))
                .active(true)
                .build();
    }

    private static WeatherIntervalResult availableInterval(WeatherHour... hours) {
        return new WeatherIntervalResult(WeatherStatus.AVAILABLE, true, false, null, List.of(hours));
    }
}