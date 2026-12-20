package sportspot.events;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.Sport;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.repository.SportRepository;
import sportspot.weather.model.IntervalWeatherScore;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.service.WeatherScoringService;
import sportspot.weather.service.WeatherService;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommunityEventService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final CommunityEventRepository eventRepository;
    private final FacilityRepository facilityRepository;
    private final SportRepository sportRepository;
    private final WeatherService weatherService;
    private final WeatherScoringService weatherScoringService;
    private final Clock clock;

    @Transactional
    public CreateCommunityEventResponse createEvent(UUID organizerId, CreateCommunityEventRequest request) {
        if (organizerId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Изисква се вход на потребител");
        }
        if (request.endAt() == null || request.startAt() == null || !request.endAt().isAfter(request.startAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Крайният час трябва да е след началния час");
        }

        Instant now = Instant.now(clock);
        if (request.expiresAt() != null && !request.expiresAt().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Срокът на валидност трябва да е в бъдещето");
        }

        Facility facility = facilityRepository.findById(request.facilityId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Спортният обект не е намерен"));

        if (!facility.isActive() || !"PUBLIC".equalsIgnoreCase(facility.getManagementType())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Общностни събития могат да се създават само за активни PUBLIC терени"
            );
        }

        Sport sport = sportRepository.findById(request.sportId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Спортът не е намерен"));

        String rawToken = generateInviteToken();
        String tokenHash = sha256Hex(rawToken);

        String normalizedTitle = (request.title() == null || request.title().isBlank())
                ? null
                : request.title().trim();

        CommunityEvent event = CommunityEvent.create(
                facility.getId(),
                sport.getId(),
                organizerId,
                normalizedTitle,
                request.startAt(),
                request.endAt(),
                tokenHash,
                request.expiresAt(),
                now
        );

        CommunityEvent saved = eventRepository.save(event);
        String invitePath = "/api/v1/invites/" + rawToken;

        return new CreateCommunityEventResponse(
                saved.getId(),
                saved.getFacilityId(),
                saved.getSportId(),
                saved.getTitle(),
                saved.getStartAt(),
                saved.getEndAt(),
                saved.getStatus(),
                saved.isActive(),
                rawToken,
                invitePath,
                saved.getExpiresAt()
        );
    }

    @Transactional
    public PublicCommunityEventResponse getPublicEventByToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Поканата е невалидна или изтекла");
        }

        String tokenHash = sha256Hex(rawToken.trim());
        CommunityEvent event = eventRepository.findByInviteTokenHash(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Поканата е невалидна или изтекла"));

        Instant now = Instant.now(clock);
        if (event.isExpiredAt(now)) {
            if (event.isActive() || CommunityEvent.STATUS_ACTIVE.equals(event.getStatus())) {
                event.markExpiredOrInactive();
                eventRepository.save(event);
            }
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Поканата е невалидна или изтекла");
        }

        Facility facility = facilityRepository.findById(event.getFacilityId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Поканата е невалидна или изтекла"));

        Sport sport = sportRepository.findById(event.getSportId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Поканата е невалидна или изтекла"));

        PublicCommunityEventResponse.WeatherStatusSummary weatherSummary = resolveWeatherSummary(facility, sport, event.getStartAt(), event.getEndAt());

        return new PublicCommunityEventResponse(
                event.getTitle(),
                sport.getName(),
                sport.getCode(),
                facility.getName(),
                facility.getAddress(),
                facility.getLatitude(),
                facility.getLongitude(),
                facility.isIndoor(),
                event.getStartAt(),
                event.getEndAt(),
                event.getStatus(),
                event.isActive(),
                weatherSummary
        );
    }

    @Transactional
    public int expireFinishedEvents(Instant now) {
        return eventRepository.deactivateExpiredEvents(
                now,
                CommunityEvent.STATUS_ACTIVE,
                CommunityEvent.STATUS_EXPIRED
        );
    }

    private PublicCommunityEventResponse.WeatherStatusSummary resolveWeatherSummary(
            Facility facility,
            Sport sport,
            Instant startAt,
            Instant endAt
    ) {
        if (facility.isIndoor()) {
            return new PublicCommunityEventResponse.WeatherStatusSummary(
                    true,
                    null,
                    null,
                    false,
                    "Закрит терен — метеорологичните условия навън не влияят.",
                    SuitabilityStatus.GREEN.name(),
                    100.0,
                    List.of()
            );
        }

        SportType sportType = mapToWeatherSportType(sport);
        if (sportType == null) {
            return unavailableWeatherSummary(
                    "Метеорологичната оценка не е налична за този спорт."
            );
        }

        try {
            WeatherIntervalResult forecast = weatherService.getHourlyForecastWithFallback(
                    facility.getLatitude(),
                    facility.getLongitude(),
                    startAt,
                    endAt
            );

            IntervalWeatherScore score = weatherScoringService.evaluateInterval(sportType, forecast);

            boolean available = score.status() != SuitabilityStatus.NEUTRAL;

            Boolean isRaining = forecast.hours().isEmpty()
                    ? null
                    : forecast.hours().stream().anyMatch(hour ->
                            hour.precipitationMmPerHour() != null
                                    && hour.precipitationMmPerHour() > 0.0
                    );

            String summary = score.explanation();
            if (summary == null || summary.isBlank()) {
                summary = forecast.message() != null && !forecast.message().isBlank()
                        ? forecast.message()
                        : "Метеорологичният статус временно не е наличен.";
            }

            return new PublicCommunityEventResponse.WeatherStatusSummary(
                    available,
                    null,
                    null,
                    isRaining,
                    summary,
                    score.status().name(),
                    available ? score.scorePercent() : null,
                    score.riskFactors()
            );
        } catch (RuntimeException ex) {
            return unavailableWeatherSummary(
                    "Метеорологичният статус временно не е наличен."
            );
        }
    }

    private static PublicCommunityEventResponse.WeatherStatusSummary unavailableWeatherSummary(
            String summary
    ) {
        return new PublicCommunityEventResponse.WeatherStatusSummary(
                false,
                null,
                null,
                null,
                summary,
                SuitabilityStatus.NEUTRAL.name(),
                null,
                List.of()
        );
    }

    private static SportType mapToWeatherSportType(Sport sport) {
        if (sport == null) {
            return null;
        }

        for (String candidate : List.of(
                sport.getCode() == null ? "" : sport.getCode(),
                sport.getName() == null ? "" : sport.getName()
        )) {
            String normalized = candidate.trim()
                    .toLowerCase(Locale.ROOT)
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .replaceAll("\\s+", " ");

            switch (normalized) {
                case "table tennis", "ping pong", "тенис на маса" ->
                        {
                            return SportType.TABLE_TENNIS;
                        }
                case "mini football", "football", "futsal",
                     "мини футбол", "футбол на малки врати" ->
                        {
                            return SportType.MINI_FOOTBALL;
                        }
                case "basketball", "баскетбол" ->
                        {
                            return SportType.BASKETBALL;
                        }
                default -> {
                    // Пробваме следващото име.
                }
            }
        }

        return null;
    }
    private String generateInviteToken() {
        byte[] randomBytes = new byte[32];
        SECURE_RANDOM.nextBytes(randomBytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
    }

    public static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 не е наличен", e);
        }
    }
}
