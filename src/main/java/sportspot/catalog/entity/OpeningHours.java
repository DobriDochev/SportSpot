package sportspot.catalog.entity;

import java.time.DayOfWeek;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Converts weekly opening hours between their stored and text forms. */
public final class OpeningHours {
    private OpeningHours() {
    }

    /** Parses {@code 08:00-22:00} for every day, or {@code MONDAY: 08:00-22:00; SUNDAY: CLOSED}. */
    public static Map<DayOfWeek, DailyHours> parse(String text) {
        String value = text == null ? "" : text.strip();
        Map<DayOfWeek, DailyHours> week = new EnumMap<>(DayOfWeek.class);
        if (value.isEmpty() || !Character.isLetter(value.charAt(0))) {
            DailyHours everyDay = DailyHours.parse(value);
            for (DayOfWeek day : DayOfWeek.values()) {
                week.put(day, everyDay);
            }
            return week;
        }
        for (String part : value.split(";")) {
            String[] dayAndHours = part.split(":", 2);
            if (dayAndHours.length != 2) {
                throw new IllegalArgumentException("Expected DAY: HH:mm-HH:mm or DAY: CLOSED");
            }
            DayOfWeek day = DayOfWeek.valueOf(dayAndHours[0].strip().toUpperCase(Locale.ROOT));
            if (week.put(day, DailyHours.parse(dayAndHours[1])) != null) {
                throw new IllegalArgumentException("Duplicate day: " + day);
            }
        }
        return week;
    }

    public static Map<DayOfWeek, DailyHours> parseDays(Map<DayOfWeek, String> days) {
        if (days == null || days.isEmpty()) {
            throw new IllegalArgumentException("Opening hours are required");
        }
        Map<DayOfWeek, DailyHours> week = new EnumMap<>(DayOfWeek.class);
        days.forEach((day, hours) -> {
            if (day == null) {
                throw new IllegalArgumentException("Day is required");
            }
            week.put(day, DailyHours.parse(hours));
        });
        return week;
    }

    public static boolean isValid(String text) {
        return succeeds(() -> parse(text));
    }

    public static boolean isValid(Map<DayOfWeek, String> days) {
        return succeeds(() -> parseDays(days));
    }

    public static Map<DayOfWeek, String> formatDays(Map<DayOfWeek, DailyHours> week) {
        Map<DayOfWeek, String> days = new EnumMap<>(DayOfWeek.class);
        week.forEach((day, hours) -> days.put(day, hours.format()));
        return days;
    }

    /** Returns text accepted by {@link #parse}, or null when no hours are set. */
    public static String format(Map<DayOfWeek, DailyHours> week) {
        if (week.isEmpty()) {
            return null;
        }
        Map<DayOfWeek, String> days = formatDays(week);
        DailyHours monday = week.get(DayOfWeek.MONDAY);
        if (days.size() == DayOfWeek.values().length && !monday.closed()
                && new HashSet<>(days.values()).size() == 1) {
            return monday.format();
        }
        return days.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining("; "));
    }

    private static boolean succeeds(Runnable parsing) {
        try {
            parsing.run();
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
