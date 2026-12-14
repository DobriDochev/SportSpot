package sportspot.booking;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.repository.FacilityRepository;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PublicCalendarService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Sofia");
    private static final long STEP_MINUTES = 30L;
    private static final long MIN_SLOT_MINUTES = 60L;
    private static final long MAX_RANGE_DAYS = 31L;
    private static final LocalTime DEFAULT_OPEN = LocalTime.of(8, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(22, 0);

    private static final Pattern TIME_RANGE_PATTERN = Pattern.compile(
            "(\\d{1,2}:\\d{2})\\s*[-–—to]+\\s*(\\d{1,2}:\\d{2})",
            Pattern.CASE_INSENSITIVE
    );

    private static final Map<String, DayOfWeek> DAY_TOKENS = Map.ofEntries(
            Map.entry("mon", DayOfWeek.MONDAY),
            Map.entry("monday", DayOfWeek.MONDAY),
            Map.entry("пн", DayOfWeek.MONDAY),
            Map.entry("пон", DayOfWeek.MONDAY),
            Map.entry("понеделник", DayOfWeek.MONDAY),

            Map.entry("tue", DayOfWeek.TUESDAY),
            Map.entry("tues", DayOfWeek.TUESDAY),
            Map.entry("tuesday", DayOfWeek.TUESDAY),
            Map.entry("вт", DayOfWeek.TUESDAY),
            Map.entry("вторник", DayOfWeek.TUESDAY),

            Map.entry("wed", DayOfWeek.WEDNESDAY),
            Map.entry("wednesday", DayOfWeek.WEDNESDAY),
            Map.entry("ср", DayOfWeek.WEDNESDAY),
            Map.entry("сряда", DayOfWeek.WEDNESDAY),

            Map.entry("thu", DayOfWeek.THURSDAY),
            Map.entry("thur", DayOfWeek.THURSDAY),
            Map.entry("thurs", DayOfWeek.THURSDAY),
            Map.entry("thursday", DayOfWeek.THURSDAY),
            Map.entry("чт", DayOfWeek.THURSDAY),
            Map.entry("четвъртък", DayOfWeek.THURSDAY),

            Map.entry("fri", DayOfWeek.FRIDAY),
            Map.entry("friday", DayOfWeek.FRIDAY),
            Map.entry("пт", DayOfWeek.FRIDAY),
            Map.entry("петък", DayOfWeek.FRIDAY),

            Map.entry("sat", DayOfWeek.SATURDAY),
            Map.entry("saturday", DayOfWeek.SATURDAY),
            Map.entry("сб", DayOfWeek.SATURDAY),
            Map.entry("събота", DayOfWeek.SATURDAY),

            Map.entry("sun", DayOfWeek.SUNDAY),
            Map.entry("sunday", DayOfWeek.SUNDAY),
            Map.entry("нд", DayOfWeek.SUNDAY),
            Map.entry("неделя", DayOfWeek.SUNDAY)
    );

    private final FacilityRepository facilityRepository;
    private final CalendarEntryRepository calendarEntryRepository;

    public PublicCalendarService(
            FacilityRepository facilityRepository,
            CalendarEntryRepository calendarEntryRepository
    ) {
        this.facilityRepository = facilityRepository;
        this.calendarEntryRepository = calendarEntryRepository;
    }

    @Transactional(readOnly = true)
    public FacilityCalendarResponse getPublicCalendar(UUID facilityId, Instant fromParam, Instant toParam) {
        Instant now = Instant.now();
        Instant from = fromParam != null ? fromParam : now;
        Instant to = toParam != null ? toParam : from.plus(Duration.ofHours(24));

        if (!from.isBefore(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Параметърът 'from' трябва да е преди 'to'");
        }

        if (Duration.between(from, to).toDays() > MAX_RANGE_DAYS) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Максималният допустим период е " + MAX_RANGE_DAYS + " дни"
            );
        }

        Facility facility = facilityRepository.findById(facilityId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Спортен обект с ID " + facilityId + " не е намерен"
                ));

        List<CalendarEntry> entries = calendarEntryRepository.findOverlappingEntries(facilityId, from, to);

        List<TimeInterval> busyIntervals = new ArrayList<>();
        List<FacilityCalendarResponse.BusySlotDto> busyDtos = new ArrayList<>();

        for (CalendarEntry entry : entries) {
            if (!isBlockingEntry(entry, now)) {
                continue;
            }
            Instant clippedStart = entry.getStartAt().isAfter(from) ? entry.getStartAt() : from;
            Instant clippedEnd = entry.getEndAt().isBefore(to) ? entry.getEndAt() : to;
            if (!clippedStart.isBefore(clippedEnd)) {
                continue;
            }
            busyIntervals.add(new TimeInterval(clippedStart, clippedEnd));
            busyDtos.add(new FacilityCalendarResponse.BusySlotDto(
                    clippedStart,
                    clippedEnd,
                    entry.getKind(),
                    entry.getStatus()
            ));
        }

        busyDtos.sort(Comparator.comparing(FacilityCalendarResponse.BusySlotDto::startAt)
                .thenComparing(FacilityCalendarResponse.BusySlotDto::endAt));

        List<TimeInterval> mergedBusy = mergeIntervals(busyIntervals);
        List<FacilityCalendarResponse.FreeSlotDto> freeSlots = calculateFreeSlots(
                facility.getOpeningHours(),
                from,
                to,
                mergedBusy
        );

        return new FacilityCalendarResponse(
                facility.getId(),
                facility.getOpeningHours(),
                from,
                to,
                busyDtos,
                freeSlots
        );
    }

    private boolean isBlockingEntry(CalendarEntry entry, Instant now) {
        String kind = entry.getKind();
        String status = entry.getStatus();

        if ("EXTERNAL_BLOCK".equalsIgnoreCase(kind)) {
            return "ACTIVE".equalsIgnoreCase(status);
        }

        if ("BOOKING".equalsIgnoreCase(kind)) {
            if ("CONFIRMED".equalsIgnoreCase(status)) {
                return true;
            }
            if ("PENDING".equalsIgnoreCase(status)) {
                return entry.getExpiresAt() == null || entry.getExpiresAt().isAfter(now);
            }
            return false;
        }

        return false;
    }

    private List<TimeInterval> mergeIntervals(List<TimeInterval> intervals) {
        if (intervals.isEmpty()) {
            return List.of();
        }
        List<TimeInterval> sorted = new ArrayList<>(intervals);
        sorted.sort(Comparator.comparing(TimeInterval::start).thenComparing(TimeInterval::end));

        List<TimeInterval> merged = new ArrayList<>();
        TimeInterval current = sorted.get(0);

        for (int i = 1; i < sorted.size(); i++) {
            TimeInterval next = sorted.get(i);
            if (!next.start().isAfter(current.end())) {
                Instant maxEnd = current.end().isAfter(next.end()) ? current.end() : next.end();
                current = new TimeInterval(current.start(), maxEnd);
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    private List<FacilityCalendarResponse.FreeSlotDto> calculateFreeSlots(
            String openingHours,
            Instant from,
            Instant to,
            List<TimeInterval> mergedBusy
    ) {
        List<FacilityCalendarResponse.FreeSlotDto> result = new ArrayList<>();

        LocalDate startDate = from.atZone(BUSINESS_ZONE).toLocalDate();
        LocalDate endDate = to.atZone(BUSINESS_ZONE).toLocalDate();

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            List<TimeInterval> openWindowsForDay = resolveOpenWindowsForDate(openingHours, date, from, to);
            for (TimeInterval window : openWindowsForDay) {
                result.addAll(extractSlotsFromWindow(window, mergedBusy));
            }
        }

        return result;
    }

    private List<TimeInterval> resolveOpenWindowsForDate(
            String openingHours,
            LocalDate date,
            Instant rangeFrom,
            Instant rangeTo
    ) {
        List<LocalTimeRange> dayRanges = parseOpeningHoursForDay(openingHours, date.getDayOfWeek());
        List<TimeInterval> windows = new ArrayList<>();

        for (LocalTimeRange timeRange : dayRanges) {
            ZonedDateTime dayStartZdt = date.atTime(timeRange.start()).atZone(BUSINESS_ZONE);
            ZonedDateTime dayEndZdt;

            if (!timeRange.end().isAfter(timeRange.start())) {
                dayEndZdt = date.plusDays(1).atTime(timeRange.end()).atZone(BUSINESS_ZONE);
            } else {
                dayEndZdt = date.atTime(timeRange.end()).atZone(BUSINESS_ZONE);
            }

            Instant start = dayStartZdt.toInstant();
            Instant end = dayEndZdt.toInstant();

            Instant clippedStart = start.isAfter(rangeFrom) ? start : rangeFrom;
            Instant clippedEnd = end.isBefore(rangeTo) ? end : rangeTo;

            if (clippedStart.isBefore(clippedEnd)) {
                windows.add(new TimeInterval(clippedStart, clippedEnd));
            }
        }

        return windows;
    }

    private List<FacilityCalendarResponse.FreeSlotDto> extractSlotsFromWindow(
            TimeInterval window,
            List<TimeInterval> mergedBusy
    ) {
        List<FacilityCalendarResponse.FreeSlotDto> slots = new ArrayList<>();
        List<TimeInterval> freeSegments = subtractBusyFromWindow(window, mergedBusy);

        for (TimeInterval segment : freeSegments) {
            Instant cursor = alignUpToStep(segment.start(), STEP_MINUTES);
            while (true) {
                Instant candidateEnd = cursor.plus(Duration.ofMinutes(MIN_SLOT_MINUTES));
                if (!candidateEnd.isAfter(segment.end())) {
                    long minutes = Duration.between(cursor, candidateEnd).toMinutes();
                    slots.add(new FacilityCalendarResponse.FreeSlotDto(cursor, candidateEnd, minutes));
                    cursor = cursor.plus(Duration.ofMinutes(STEP_MINUTES));
                } else {
                    break;
                }
            }
        }

        return slots;
    }

    private List<TimeInterval> subtractBusyFromWindow(TimeInterval window, List<TimeInterval> mergedBusy) {
        List<TimeInterval> segments = new ArrayList<>();
        segments.add(window);

        for (TimeInterval busy : mergedBusy) {
            if (!busy.end().isAfter(window.start())) {
                continue;
            }
            if (!busy.start().isBefore(window.end())) {
                break;
            }

            List<TimeInterval> nextSegments = new ArrayList<>();
            for (TimeInterval seg : segments) {
                if (!busy.start().isBefore(seg.end()) || !busy.end().isAfter(seg.start())) {
                    nextSegments.add(seg);
                } else {
                    if (busy.start().isAfter(seg.start())) {
                        nextSegments.add(new TimeInterval(seg.start(), busy.start()));
                    }
                    if (busy.end().isBefore(seg.end())) {
                        nextSegments.add(new TimeInterval(busy.end(), seg.end()));
                    }
                }
            }
            segments = nextSegments;
        }

        return segments;
    }

    private Instant alignUpToStep(Instant instant, long stepMinutes) {
        ZonedDateTime zdt = instant.atZone(BUSINESS_ZONE);
        ZonedDateTime dayStart = zdt.toLocalDate().atStartOfDay(BUSINESS_ZONE);
        long minutesFromDayStart = Duration.between(dayStart, zdt).toMinutes();
        if (minutesFromDayStart <= 0) {
            return dayStart.toInstant();
        }
        long remainder = minutesFromDayStart % stepMinutes;
        if (remainder == 0 && zdt.getSecond() == 0 && zdt.getNano() == 0) {
            return zdt.toInstant();
        }
        long alignedMinutes = ((minutesFromDayStart / stepMinutes) + 1) * stepMinutes;
        return dayStart.plusMinutes(alignedMinutes).toInstant();
    }

    private List<LocalTimeRange> parseOpeningHoursForDay(String openingHours, DayOfWeek dayOfWeek) {
        if (openingHours == null || openingHours.isBlank()) {
            return List.of(new LocalTimeRange(DEFAULT_OPEN, DEFAULT_CLOSE));
        }

        String normalized = openingHours.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("24/7") || normalized.contains("00:00-24:00") || normalized.contains("00:00 - 24:00")) {
            return List.of(new LocalTimeRange(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT));
        }

        if (normalized.equals("closed") || normalized.equals("почивен ден") || normalized.equals("затворено")) {
            return List.of();
        }

        String[] parts = openingHours.split("[,;\\n]+");
        List<LocalTimeRange> daySpecificRanges = new ArrayList<>();
        List<LocalTimeRange> genericRanges = new ArrayList<>();
        boolean foundAnyDayRule = false;

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            Set<DayOfWeek> days = extractDays(trimmed);
            List<LocalTimeRange> times = extractTimeRanges(trimmed);

            if (!days.isEmpty()) {
                foundAnyDayRule = true;
                if (days.contains(dayOfWeek)) {
                    if (isClosedToken(trimmed)) {
                        return List.of();
                    }
                    daySpecificRanges.addAll(times);
                }
            } else if (!times.isEmpty()) {
                genericRanges.addAll(times);
            }
        }

        if (!daySpecificRanges.isEmpty()) {
            return daySpecificRanges;
        }
        if (foundAnyDayRule) {
            return List.of();
        }
        if (!genericRanges.isEmpty()) {
            return genericRanges;
        }

        return List.of(new LocalTimeRange(DEFAULT_OPEN, DEFAULT_CLOSE));
    }

    private boolean isClosedToken(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.contains("closed") || lower.contains("почивен") || lower.contains("затворен");
    }

    private Set<DayOfWeek> extractDays(String text) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        String cleaned = text.toLowerCase(Locale.ROOT).replaceAll("[^a-zа-я\\s\\-–—]", " ");
        String[] tokens = cleaned.split("\\s+");

        for (int i = 0; i < tokens.length; i++) {
            String token = tokens[i].trim();
            if (token.isEmpty()) {
                continue;
            }
            if (token.contains("-") || token.contains("–") || token.contains("—")) {
                String[] rangeParts = token.split("[-–—]+");
                if (rangeParts.length == 2) {
                    DayOfWeek start = DAY_TOKENS.get(rangeParts[0]);
                    DayOfWeek end = DAY_TOKENS.get(rangeParts[1]);
                    if (start != null && end != null) {
                        addDayRange(days, start, end);
                        continue;
                    }
                }
            }
            DayOfWeek single = DAY_TOKENS.get(token);
            if (single != null) {
                days.add(single);
            }
        }

        return days;
    }

    private void addDayRange(Set<DayOfWeek> days, DayOfWeek start, DayOfWeek end) {
        int current = start.getValue();
        int target = end.getValue();
        days.add(DayOfWeek.of(current));
        while (current != target) {
            current = (current % 7) + 1;
            days.add(DayOfWeek.of(current));
        }
    }

    private List<LocalTimeRange> extractTimeRanges(String text) {
        List<LocalTimeRange> ranges = new ArrayList<>();
        Matcher matcher = TIME_RANGE_PATTERN.matcher(text);
        while (matcher.find()) {
            LocalTime start = parseFlexibleTime(matcher.group(1));
            LocalTime end = parseFlexibleTime(matcher.group(2));
            if (start != null && end != null) {
                ranges.add(new LocalTimeRange(start, end));
            }
        }
        return ranges;
    }

    private LocalTime parseFlexibleTime(String raw) {
        String normalized = raw.trim().length() == 4 ? "0" + raw.trim() : raw.trim();
        if ("24:00".equals(normalized)) {
            return LocalTime.MIDNIGHT;
        }
        try {
            return LocalTime.parse(normalized, DateTimeFormatter.ofPattern("HH:mm"));
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private record TimeInterval(Instant start, Instant end) {
    }

    private record LocalTimeRange(LocalTime start, LocalTime end) {
    }
}
