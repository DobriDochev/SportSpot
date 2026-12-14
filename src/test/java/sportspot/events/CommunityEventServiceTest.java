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
import sportspot.weather.model.WeatherData;
import sportspot.weather.service.WeatherService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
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
    void getPublicEventByToken_returnsEventAndWeatherWithoutPersonalDataOrHash() {
        String rawToken = "sample-invite-token-123";
        String hash = CommunityEventService.sha256Hex(rawToken);
        CommunityEvent event = CommunityEvent.create(
                facilityId,
                sportId,
                organizerId,
                "Неделен турнир",
                Instant.parse("2026-06-15T12:00:00Z"),
                Instant.parse("2026-06-15T14:00:00Z"),
                hash,
                null,
                Instant.parse("2026-06-15T10:00:00Z")
        );

        when(eventRepository.findByInviteTokenHash(hash)).thenReturn(Optional.of(event));
        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(publicOutdoorFacility));
        when(sportRepository.findById(sportId)).thenReturn(Optional.of(footballSport));
        when(weatherService.getWeatherData("София")).thenReturn(new WeatherData(24.5, 11.0, false));

        PublicCommunityEventResponse publicResponse = service.getPublicEventByToken(rawToken);

        assertThat(publicResponse.title()).isEqualTo("Неделен турнир");
        assertThat(publicResponse.sportName()).isEqualTo("Футбол");
        assertThat(publicResponse.facilityName()).isEqualTo("Южен парк игрище");
        assertThat(publicResponse.weather().available()).isTrue();
        assertThat(publicResponse.weather().temperature()).isEqualTo(24.5);
        assertThat(publicResponse.weather().isRaining()).isFalse();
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
