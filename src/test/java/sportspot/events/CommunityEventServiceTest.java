package sportspot.events;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.Sport;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.repository.SportRepository;
import sportspot.weather.model.IntervalWeatherScore;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherHour;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.model.WeatherStatus;
import sportspot.weather.service.WeatherScoringService;
import sportspot.weather.service.WeatherService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommunityEventServiceTest {

    @Mock
    private CommunityEventRepository eventRepository;

    @Mock
    private FacilityRepository facilityRepository;

    @Mock
    private SportRepository sportRepository;

    @Mock
    private WeatherService weatherService;

    @Mock
    private WeatherScoringService weatherScoringService;

    private Clock clock;
    private CommunityEventService service;

    private UUID organizerId;
    private UUID facilityId;
    private UUID sportId;
    private Facility publicOutdoorFacility;
    private Sport footballSport;

    @BeforeEach
    void setUp() {
        Instant fixedNow = Instant.parse("2026-06-15T10:00:00Z");
        clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        service = new CommunityEventService(
                eventRepository,
                facilityRepository,
                sportRepository,
                weatherService,
                weatherScoringService,
                clock
        );

        organizerId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        sportId = UUID.randomUUID();

        publicOutdoorFacility = new Facility();
        ReflectionTestUtils.setField(publicOutdoorFacility, "id", facilityId);
        ReflectionTestUtils.setField(publicOutdoorFacility, "name", "Южен парк игрище");
        ReflectionTestUtils.setField(publicOutdoorFacility, "address", "бул. Гоце Делчев, София");
        ReflectionTestUtils.setField(publicOutdoorFacility, "indoor", false);
        ReflectionTestUtils.setField(publicOutdoorFacility, "managementType", "PUBLIC");
        ReflectionTestUtils.setField(publicOutdoorFacility, "active", true);
        ReflectionTestUtils.setField(publicOutdoorFacility, "latitude", 42.6977);
        ReflectionTestUtils.setField(publicOutdoorFacility, "longitude", 23.3219);

        footballSport = Sport.builder()
                .id(sportId)
                .code("FOOTBALL")
                .name("Футбол")
                .weightTemp(BigDecimal.ONE)
                .weightWind(BigDecimal.ONE)
                .weightPrecipitation(BigDecimal.ONE)
                .build();
    }

    @Test
    void createEvent_generatesTokenAndStoresOnlySha256HashWithoutCalendarEntries() {
        Instant startAt = Instant.parse("2026-06-15T14:00:00Z");
        Instant endAt = Instant.parse("2026-06-15T16:00:00Z");
        CreateCommunityEventRequest request = new CreateCommunityEventRequest(
                facilityId,
                sportId,
                "Вечерен мач",
                startAt,
                endAt,
                null
        );

        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(publicOutdoorFacility));
        when(sportRepository.findById(sportId)).thenReturn(Optional.of(footballSport));
        when(eventRepository.save(any(CommunityEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateCommunityEventResponse response = service.createEvent(organizerId, request);

        assertThat(response.inviteToken()).isNotBlank();
        assertThat(response.invitePath()).isEqualTo("/api/v1/invites/" + response.inviteToken());
        assertThat(response.active()).isTrue();
        assertThat(response.status()).isEqualTo(CommunityEvent.STATUS_ACTIVE);

        ArgumentCaptor<CommunityEvent> captor = ArgumentCaptor.forClass(CommunityEvent.class);
        verify(eventRepository).save(captor.capture());
        CommunityEvent saved = captor.getValue();

        String expectedHash = CommunityEventService.sha256Hex(response.inviteToken());
        assertThat(saved.getInviteTokenHash()).isEqualTo(expectedHash);
        assertThat(saved.getInviteTokenHash()).isNotEqualTo(response.inviteToken());
        assertThat(saved.getInviteTokenHash()).hasSize(64);
        assertThat(saved.getOrganizerId()).isEqualTo(organizerId);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void eventExpiresAtTheEarlierOfItsEndAndInviteDeadline(boolean inviteEndsFirst) {
        Instant deadline = clock.instant();
        Instant endAt = inviteEndsFirst ? deadline.plusSeconds(60) : deadline;
        Instant inviteExpiresAt = inviteEndsFirst ? deadline : null;
        CommunityEvent event = CommunityEvent.create(facilityId, sportId, organizerId, "Match",
                deadline.minusSeconds(60), endAt, "hash", inviteExpiresAt, deadline.minusSeconds(120));

        assertThat(event.isExpiredAt(deadline.minusNanos(1))).isFalse();
        assertThat(event.isExpiredAt(deadline)).isTrue();
        assertThat(event.isExpiredAt(deadline.plusNanos(1))).isTrue();
    }

    @Test
    void createEvent_rejectsNonPublicOrInactiveFacility() {
        Facility ownedFacility = new Facility();
        ReflectionTestUtils.setField(ownedFacility, "id", facilityId);
        ReflectionTestUtils.setField(ownedFacility, "managementType", "OWNER");
        ReflectionTestUtils.setField(ownedFacility, "active", true);

        CreateCommunityEventRequest request = new CreateCommunityEventRequest(
                facilityId,
                sportId,
                "Тренировка",
                Instant.parse("2026-06-15T14:00:00Z"),
                Instant.parse("2026-06-15T15:00:00Z"),
                null
        );

        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(ownedFacility));

        assertThatThrownBy(() -> service.createEvent(organizerId, request))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        verify(eventRepository, never()).save(any());
    }

    @Test
    void getPublicEventByToken_returnsCoordinatesAndWeatherForEventInterval() {
        String rawToken = "sample-invite-token-123";
        String hash = CommunityEventService.sha256Hex(rawToken);

        Instant startAt = Instant.parse("2026-06-15T12:00:00Z");
        Instant endAt = Instant.parse("2026-06-15T14:00:00Z");

        CommunityEvent event = CommunityEvent.create(
                facilityId,
                sportId,
                organizerId,
                "Неделен турнир",
                startAt,
                endAt,
                hash,
                null,
                Instant.parse("2026-06-15T10:00:00Z")
        );

        WeatherIntervalResult forecast = new WeatherIntervalResult(
                WeatherStatus.AVAILABLE,
                true,
                false,
                "Hourly forecast available",
                List.of(new WeatherHour(startAt, 24.5, 2.0, 3.0, 0.0))
        );

        IntervalWeatherScore score = new IntervalWeatherScore(
                SportType.MINI_FOOTBALL,
                SuitabilityStatus.GREEN,
                82.5,
                false,
                List.of(),
                List.of(),
                "Подходящи метеорологични условия.",
                List.of()
        );

        when(eventRepository.findByInviteTokenHash(hash)).thenReturn(Optional.of(event));
        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(publicOutdoorFacility));
        when(sportRepository.findById(sportId)).thenReturn(Optional.of(footballSport));

        when(weatherService.getHourlyForecastWithFallback(
                42.6977,
                23.3219,
                startAt,
                endAt
        )).thenReturn(forecast);

        when(weatherScoringService.evaluateInterval(SportType.MINI_FOOTBALL, forecast))
                .thenReturn(score);

        PublicCommunityEventResponse publicResponse = service.getPublicEventByToken(rawToken);

        assertThat(publicResponse.title()).isEqualTo("Неделен турнир");
        assertThat(publicResponse.sportName()).isEqualTo("Футбол");
        assertThat(publicResponse.facilityName()).isEqualTo("Южен парк игрище");
        assertThat(publicResponse.latitude()).isEqualTo(42.6977);
        assertThat(publicResponse.longitude()).isEqualTo(23.3219);
        assertThat(publicResponse.startAt()).isEqualTo(startAt);
        assertThat(publicResponse.endAt()).isEqualTo(endAt);

        assertThat(publicResponse.weather().available()).isTrue();
        assertThat(publicResponse.weather().status()).isEqualTo("GREEN");
        assertThat(publicResponse.weather().scorePercent()).isEqualTo(82.5);
        assertThat(publicResponse.weather().riskFactors()).isEmpty();
        assertThat(publicResponse.weather().summary())
                .isEqualTo("Подходящи метеорологични условия.");
        assertThat(publicResponse.weather().isRaining()).isFalse();

        verify(weatherService).getHourlyForecastWithFallback(
                42.6977,
                23.3219,
                startAt,
                endAt
        );
        verify(weatherScoringService).evaluateInterval(SportType.MINI_FOOTBALL, forecast);
    }
    @Test
    void getPublicEventByToken_marksExpiredEventInactiveAndReturnsNotFound() {
        String rawToken = "expired-token";
        String hash = CommunityEventService.sha256Hex(rawToken);
        CommunityEvent pastEvent = CommunityEvent.create(
                facilityId,
                sportId,
                organizerId,
                "Минало събитие",
                Instant.parse("2026-06-15T07:00:00Z"),
                Instant.parse("2026-06-15T09:00:00Z"),
                hash,
                null,
                Instant.parse("2026-06-15T06:00:00Z")
        );

        when(eventRepository.findByInviteTokenHash(hash)).thenReturn(Optional.of(pastEvent));
        when(eventRepository.save(any(CommunityEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> service.getPublicEventByToken(rawToken))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(pastEvent.isActive()).isFalse();
        assertThat(pastEvent.getStatus()).isEqualTo(CommunityEvent.STATUS_EXPIRED);
        verify(eventRepository).save(pastEvent);
    }
}
