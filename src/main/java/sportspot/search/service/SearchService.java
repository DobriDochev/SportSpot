package sportspot.search.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.booking.CalendarEntry;
import sportspot.booking.CalendarEntryRepository;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.entity.Sport;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.catalog.repository.SportRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.search.dto.FacilityAvailabilityStatus;
import sportspot.search.dto.SearchFacilityResult;
import sportspot.search.dto.SearchRequest;
import sportspot.search.dto.SearchResponse;
import sportspot.search.service.GeoLocationResolver.Coordinates;
import sportspot.weather.model.IntervalWeatherScore;
import sportspot.weather.model.SportType;
import sportspot.weather.model.SuitabilityStatus;
import sportspot.weather.model.WeatherIntervalResult;
import sportspot.weather.service.WeatherScoringService;
import sportspot.weather.service.WeatherService;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SearchService {

    public static final ZoneId SOFIA_ZONE = ZoneId.of("Europe/Sofia");
    public static final int MAX_FORECAST_DAYS = 5;
    public static final int MIN_DURATION_MINUTES = 30;
    public static final int MAX_DURATION_MINUTES = 480;

    private static final String PUBLIC_COORDINATION_NOTE =
            "Обществен терен – координация на група (без гаранция за ексклузивна резервация)";

    private final FacilityRepository facilityRepository;
    private final SportRepository sportRepository;
    private final CalendarEntryRepository calendarEntryRepository;
    private final WeatherService weatherService;
    private final WeatherScoringService weatherScoringService;
    private final GeoLocationResolver geoLocationResolver;
    private final OpeningHoursEvaluator openingHoursEvaluator;
    private final Clock clock;

    public SearchService(
            FacilityRepository facilityRepository,
            SportRepository sportRepository,
            CalendarEntryRepository calendarEntryRepository,
            WeatherService weatherService,
            WeatherScoringService weatherScoringService,
            GeoLocationResolver geoLocationResolver,
            OpeningHoursEvaluator openingHoursEvaluator,
            Clock clock
    ) {
        this.facilityRepository = facilityRepository;
        this.sportRepository = sportRepository;
        this.calendarEntryRepository = calendarEntryRepository;
        this.weatherService = weatherService;
        this.weatherScoringService = weatherScoringService;
        this.geoLocationResolver = geoLocationResolver;
        this.openingHoursEvaluator = openingHoursEvaluator;
        this.clock = clock;
    }

    public SearchResponse search(SearchRequest request) {
        if (request == null) {
            throw new BusinessRuleException(
                    "INVALID_SEARCH_REQUEST",
                    "Заявката за търсене не може да бъде празна",
                    HttpStatus.BAD_REQUEST
            );
        }

        ResolvedSport resolvedSport = resolveSport(request);
        Instant now = Instant.now(clock);
        TimeWindow window = validateAndResolveWindow(request, now);

        List<Facility> facilities = facilityRepository.findActiveFacilities(resolvedSport.queryValue(), null);
        Coordinates referencePoint = geoLocationResolver.resolveReferencePoint(
                facilities, request.district(), request.latitude(), request.longitude());

        List<UUID> managedFacilityIds = facilities.stream()
                .filter(SearchService::isManaged)
                .map(Facility::getId)
                .toList();

        Map<UUID, List<CalendarEntry>> overlappingByFacility = managedFacilityIds.isEmpty()
                ? Map.of()
                : calendarEntryRepository
                        .findOverlappingEntriesByFacilityIds(managedFacilityIds, window.startUtc(), window.endUtc())
                        .stream()
                        .collect(Collectors.groupingBy(CalendarEntry::getFacilityId));

        List<SearchFacilityResult> evaluated = facilities.stream()
                .map(facility -> evaluateFacility(
                        facility,
                        resolvedSport.sportType(),
                        window,
                        now,
                        referencePoint,
                        request.district(),
                        overlappingByFacility.getOrDefault(facility.getId(), List.of())
                ))
                .toList();

        WeatherSummary summary = summarizeOutdoorWeather(evaluated);
        boolean badWeatherDetected = summary.overallStatus() == SuitabilityStatus.RED;

        List<SearchFacilityResult> rankedResults = evaluated.stream()
                .sorted(buildComparator(badWeatherDetected))
                .toList();

        List<SearchFacilityResult> indoorAlternatives = badWeatherDetected
                ? rankedResults.stream()
                        .filter(SearchFacilityResult::indoor)
                        .filter(SearchFacilityResult::availableForInterval)
                        .toList()
                : List.of();

        return new SearchResponse(
                resolvedSport.sportType(),
                window.startUtc(),
                window.endUtc(),
                referencePoint.latitude(),
                referencePoint.longitude(),
                summary.overallStatus(),
                summary.lowestOutdoorScorePercent(),
                badWeatherDetected,
                summary.notice(),
                rankedResults,
                indoorAlternatives
        );
    }

    private SearchFacilityResult evaluateFacility(
            Facility facility,
            SportType sportType,
            TimeWindow window,
            Instant now,
            Coordinates referencePoint,
            String district,
            List<CalendarEntry> overlappingEntries
    ) {
        double distanceKm = geoLocationResolver.distanceKm(
                referencePoint.latitude(),
                referencePoint.longitude(),
                facility.getLatitude(),
                facility.getLongitude()
        );
        boolean matchesDistrict = geoLocationResolver.matchesDistrict(facility, district);

        AvailabilityEvaluation availability = evaluateAvailability(facility, window, now, overlappingEntries);
        WeatherEvaluation weather = evaluateWeatherForFacility(facility, sportType, window);
        String explanation = buildFacilityExplanation(facility, availability, weather);

        return new SearchFacilityResult(
                facility.getId(),
                facility.getName(),
                facility.getAddress(),
                facility.getLatitude(),
                facility.getLongitude(),
                facility.isIndoor(),
                facility.getManagementType(),
                facility.getSurface(),
                facility.getMaintenanceStatus(),
                distanceKm,
                matchesDistrict,
                availability.status(),
                availability.availableForInterval(),
                availability.coordinationOnly(),
                availability.exclusiveReservationAvailable(),
                availability.note(),
                weather.status(),
                weather.scorePercent(),
                weather.suitabilityProven(),
                weather.riskFactors(),
                explanation
        );
    }

    private static String buildFacilityExplanation(
            Facility facility,
            AvailabilityEvaluation availability,
            WeatherEvaluation weather
    ) {
        if (availability.availableForInterval()) {
            return weather.explanation();
        }
        if (facility.isIndoor()) {
            return "Закрит обект — независим от атмосферните условия, но не се препоръчва за избрания период: "
                    + availability.note() + ".";
        }
        if (weather.status() == SuitabilityStatus.NEUTRAL) {
            return weather.explanation();
        }
        return weather.explanation() + " Обектът не е наличен за избрания период: " + availability.note() + ".";
    }
    
    private AvailabilityEvaluation evaluateAvailability(
            Facility facility,
            TimeWindow window,
            Instant now,
            List<CalendarEntry> overlappingEntries
    ) {
        boolean activeMaintenance = "ACTIVE".equalsIgnoreCase(facility.getMaintenanceStatus());
        boolean managed = isManaged(facility);

        if (!activeMaintenance) {
            return new AvailabilityEvaluation(
                    FacilityAvailabilityStatus.UNAVAILABLE,
                    false,
                    !managed,
                    false,
                    "Обектът е временно в поддръжка"
            );
        }

        if (!managed) {
            return new AvailabilityEvaluation(
                    FacilityAvailabilityStatus.COORDINATION_ONLY,
                    true,
                    true,
                    false,
                    PUBLIC_COORDINATION_NOTE
            );
        }

        if (!openingHoursEvaluator.isOpenDuring(facility.getOpeningHours(), window.startUtc(), window.endUtc())) {
            return new AvailabilityEvaluation(
                    FacilityAvailabilityStatus.UNAVAILABLE,
                    false,
                    false,
                    false,
                    "Извън обявеното работно време"
            );
        }

        boolean hasBlockingEntry = overlappingEntries.stream()
                .anyMatch(entry -> isBlockingEntry(entry, now));
        if (hasBlockingEntry) {
            return new AvailabilityEvaluation(
                    FacilityAvailabilityStatus.UNAVAILABLE,
                    false,
                    false,
                    false,
                    "Слотът е зает за избрания интервал"
            );
        }

        return new AvailabilityEvaluation(
                FacilityAvailabilityStatus.AVAILABLE,
                true,
                false,
                true,
                "Свободен слот за резервация"
        );
    }

    private WeatherEvaluation evaluateWeatherForFacility(
            Facility facility,
            SportType sportType,
            TimeWindow window
    ) {
        if (facility.isIndoor()) {
            return new WeatherEvaluation(
                    SuitabilityStatus.GREEN,
                    100.0,
                    true,
                    List.of(),
                    "Закрит обект — независим от атмосферните условия."
            );
        }

        WeatherIntervalResult intervalResult = weatherService.getHourlyForecastWithFallback(
                facility.getLatitude(),
                facility.getLongitude(),
                window.startUtc(),
                window.endUtc()
        );
        IntervalWeatherScore score = weatherScoringService.evaluateInterval(sportType, intervalResult);

        if (score.status() == SuitabilityStatus.NEUTRAL) {
            return new WeatherEvaluation(
                    SuitabilityStatus.NEUTRAL,
                    null,
                    false,
                    List.of(),
                    score.explanation()
            );
        }

        return new WeatherEvaluation(
                score.status(),
                score.scorePercent(),
                score.status() == SuitabilityStatus.GREEN,
                score.riskFactors(),
                score.explanation()
        );
    }

    private static Comparator<SearchFacilityResult> buildComparator(boolean badWeatherDetected) {
        if (badWeatherDetected) {
            return Comparator
                    .comparing((SearchFacilityResult r) -> r.indoor() && r.availableForInterval()).reversed()
                    .thenComparing(SearchFacilityResult::availableForInterval, Comparator.reverseOrder())
                    .thenComparing(r -> statusPriority(r.weatherStatus()))
                    .thenComparing(SearchFacilityResult::matchesDistrict, Comparator.reverseOrder())
                    .thenComparingDouble(SearchFacilityResult::distanceKm)
                    .thenComparing(SearchFacilityResult::name, String.CASE_INSENSITIVE_ORDER);
        }

        return Comparator
                .comparing((SearchFacilityResult r) -> statusPriority(r.weatherStatus()))
                .thenComparing(SearchFacilityResult::availableForInterval, Comparator.reverseOrder())
                .thenComparing(SearchFacilityResult::matchesDistrict, Comparator.reverseOrder())
                .thenComparing(
                        r -> r.weatherScorePercent() != null ? r.weatherScorePercent() : -1.0,
                        Comparator.reverseOrder()
                )
                .thenComparingDouble(SearchFacilityResult::distanceKm)
                .thenComparing(SearchFacilityResult::name, String.CASE_INSENSITIVE_ORDER);
    }

    private static int statusPriority(SuitabilityStatus status) {
        return switch (status) {
            case GREEN -> 0;
            case NEUTRAL -> 1;
            case RED -> 2;
        };
    }

    private static WeatherSummary summarizeOutdoorWeather(List<SearchFacilityResult> evaluated) {
        List<SearchFacilityResult> outdoor = evaluated.stream()
                .filter(r -> !r.indoor())
                .toList();

        if (outdoor.isEmpty()) {
            return new WeatherSummary(SuitabilityStatus.NEUTRAL, null, null);
        }

        boolean anyRed = outdoor.stream().anyMatch(r -> r.weatherStatus() == SuitabilityStatus.RED);
        boolean allNeutral = outdoor.stream().allMatch(r -> r.weatherStatus() == SuitabilityStatus.NEUTRAL);

        if (allNeutral) {
            String notice = outdoor.stream()
                    .map(SearchFacilityResult::weatherExplanation)
                    .filter(s -> s != null && !s.isBlank())
                    .findFirst()
                    .orElse("Метеорологичната прогноза временно не е налична. Обектите се показват с неутрален статус.");
            return new WeatherSummary(SuitabilityStatus.NEUTRAL, null, notice);
        }

        Double lowestScore = outdoor.stream()
                .map(SearchFacilityResult::weatherScorePercent)
                .filter(s -> s != null)
                .min(Double::compareTo)
                .orElse(null);

        if (anyRed) {
            List<String> redRisks = outdoor.stream()
                    .filter(r -> r.weatherStatus() == SuitabilityStatus.RED)
                    .flatMap(r -> r.riskFactors().stream())
                    .toList();
            String risks = String.join("; ", WeatherScoringService.deduplicateRiskFactors(redRisks));
            String notice = risks.isBlank()
                    ? "Неблагоприятни метеорологични условия за игра на открито. Препоръчват се закрити алтернативи."
                    : "Неблагоприятни условия на открито (" + risks + "). Препоръчват се закрити алтернативи.";
            return new WeatherSummary(SuitabilityStatus.RED, lowestScore, notice);
        }

        boolean anyNeutral = outdoor.stream().anyMatch(r -> r.weatherStatus() == SuitabilityStatus.NEUTRAL);
        if (anyNeutral) {
            return new WeatherSummary(
                    SuitabilityStatus.NEUTRAL,
                    lowestScore,
                    "Част от метеорологичните данни липсват; прегледайте детайлите за всеки обект."
            );
        }

        return new WeatherSummary(
                SuitabilityStatus.GREEN,
                lowestScore,
                "Благоприятни метеорологични условия за игра на открито."
        );
    }

    private ResolvedSport resolveSport(SearchRequest request) {
        if (request.sportId() != null) {
            Sport sport = sportRepository.findById(request.sportId())
                    .orElseThrow(() -> new BusinessRuleException(
                            "SPORT_NOT_FOUND",
                            "Спорт с идентификатор " + request.sportId() + " не е намерен",
                            HttpStatus.BAD_REQUEST
                    ));
            SportType mapped = mapToSportType(sport.getCode(), sport.getName());
            return new ResolvedSport(mapped, sport.getCode());
        }

        if (request.sport() == null || request.sport().isBlank()) {
            throw new BusinessRuleException(
                    "SPORT_REQUIRED",
                    "Изборът на спорт е задължителен",
                    HttpStatus.BAD_REQUEST
            );
        }

        String raw = request.sport().trim();
        SportType mapped = mapToSportType(raw, raw);
        return new ResolvedSport(mapped, mapped.name());
    }

    private static SportType mapToSportType(String code, String name) {
        for (String candidate : List.of(code == null ? "" : code, name == null ? "" : name)) {
            String normalized = candidate.trim().toLowerCase(Locale.ROOT)
                    .replace('_', ' ')
                    .replace('-', ' ')
                    .replaceAll("\\s+", " ");
            switch (normalized) {
                case "table tennis", "ping pong", "тенис на маса" -> {
                    return SportType.TABLE_TENNIS;
                }
                case "mini football", "football", "futsal", "мини футбол", "футбол на малки врати" -> {
                    return SportType.MINI_FOOTBALL;
                }
                case "basketball", "баскетбол" -> {
                    return SportType.BASKETBALL;
                }
                default -> {
                    // try next candidate
                }
            }
        }
        throw new BusinessRuleException(
                "UNSUPPORTED_SPORT",
                "Неподдържан спорт: " + (code != null && !code.isBlank() ? code : name),
                HttpStatus.BAD_REQUEST
        );
    }

    private static TimeWindow validateAndResolveWindow(SearchRequest request, Instant now) {
        if (request.durationMinutes() == null) {
            throw new BusinessRuleException(
                    "SEARCH_TIME_REQUIRED",
                    "Продължителността е задължителна",
                    HttpStatus.BAD_REQUEST
            );
        }

        int duration = request.durationMinutes();
        if (duration < MIN_DURATION_MINUTES || duration > MAX_DURATION_MINUTES) {
            throw new BusinessRuleException(
                    "INVALID_DURATION",
                    "Продължителността трябва да е между " + MIN_DURATION_MINUTES
                            + " и " + MAX_DURATION_MINUTES + " минути",
                    HttpStatus.BAD_REQUEST
            );
        }

        Instant startUtc = resolveStartUtc(request);
        Instant endUtc = startUtc.plus(Duration.ofMinutes(duration));

        if (!startUtc.isAfter(now)) {
            throw new BusinessRuleException(
                    "PAST_SEARCH_TIME",
                    "Началният час трябва да бъде в бъдещето",
                    HttpStatus.BAD_REQUEST
            );
        }

        Instant maxHorizon = now.plus(Duration.ofDays(MAX_FORECAST_DAYS));
        if (endUtc.isAfter(maxHorizon)) {
            throw new BusinessRuleException(
                    "FORECAST_HORIZON_EXCEEDED",
                    "Търсенето е допустимо само в рамките на 5-дневния прогнозен хоризонт",
                    HttpStatus.BAD_REQUEST
            );
        }

        return new TimeWindow(startUtc, endUtc);
    }
    
    private static Instant resolveStartUtc(SearchRequest request) {
        boolean hasStartAt = request.startAt() != null;
        boolean hasDateOrTime = request.date() != null || request.startTime() != null;

        if (hasStartAt && hasDateOrTime) {
            throw new BusinessRuleException(
                    "CONFLICTING_SEARCH_TIME",
                    "Подайте или startAt, или date и startTime, но не и двете",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (hasStartAt) {
            return request.startAt();
        }

        if (request.date() == null || request.startTime() == null) {
            throw new BusinessRuleException(
                    "SEARCH_TIME_REQUIRED",
                    "Необходимо е да подадете startAt или дата и начален час",
                    HttpStatus.BAD_REQUEST
            );
        }

        return ZonedDateTime.of(request.date(), request.startTime(), SOFIA_ZONE).toInstant();
    }

    private static boolean isManaged(Facility facility) {
        return "MANAGED".equalsIgnoreCase(facility.getManagementType());
    }

    private static boolean isBlockingEntry(CalendarEntry entry, Instant now) {
        if ("EXTERNAL_BLOCK".equalsIgnoreCase(entry.getKind())) {
            return "ACTIVE".equalsIgnoreCase(entry.getStatus());
        }
        if ("BOOKING".equalsIgnoreCase(entry.getKind())) {
            if ("CONFIRMED".equalsIgnoreCase(entry.getStatus())) {
                return true;
            }
            if ("PENDING".equalsIgnoreCase(entry.getStatus())) {
                return entry.getExpiresAt() == null || entry.getExpiresAt().isAfter(now);
            }
        }
        return false;
    }

    private record ResolvedSport(SportType sportType, String queryValue) {
    }

    private record TimeWindow(Instant startUtc, Instant endUtc) {
    }

    private record AvailabilityEvaluation(
            FacilityAvailabilityStatus status,
            boolean availableForInterval,
            boolean coordinationOnly,
            boolean exclusiveReservationAvailable,
            String note
    ) {
    }

    private record WeatherEvaluation(
            SuitabilityStatus status,
            Double scorePercent,
            boolean suitabilityProven,
            List<String> riskFactors,
            String explanation
    ) {
    }

    private record WeatherSummary(
            SuitabilityStatus overallStatus,
            Double lowestOutdoorScorePercent,
            String notice
    ) {
    }
}