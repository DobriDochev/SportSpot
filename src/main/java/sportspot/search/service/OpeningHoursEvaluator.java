package sportspot.search.service;

import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class OpeningHoursEvaluator {

    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Sofia");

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

    public boolean isOpenDuring(String openingHours, Instant startUtc, Instant endUtc) {
        if (startUtc == null || endUtc == null || !startUtc.isBefore(endUtc)) {
            return false;
        }

        ZonedDateTime startLocal = startUtc.atZone(BUSINESS_ZONE);
        LocalDate startDate = startLocal.toLocalDate();

        List<LocalTimeRange> dayRanges = parseOpeningHoursForDay(openingHours, startDate.getDayOfWeek());
        for (LocalTimeRange range : dayRanges) {
            ZonedDateTime windowStart = startDate.atTime(range.start()).atZone(BUSINESS_ZONE);
            ZonedDateTime windowEnd = !range.end().isAfter(range.start())
                    ? startDate.plusDays(1).atTime(range.end()).atZone(BUSINESS_ZONE)
                    : startDate.atTime(range.end()).atZone(BUSINESS_ZONE);

            if (!startUtc.isBefore(windowStart.toInstant()) && !endUtc.isAfter(windowEnd.toInstant())) {
                return true;
            }
        }
        return false;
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

        for (String rawToken : tokens) {
            String token = rawToken.trim();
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

    private record LocalTimeRange(LocalTime start, LocalTime end) {
    }
}