package sportspot.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Opening hours for one day, in Europe/Sofia wall-clock time. Closing at 00:00 means midnight at the end of the day.
 * LOCAL_TIME keeps hibernate.jdbc.time_zone from shifting the stored values to UTC.
 */
@Embeddable
public record DailyHours(
        @Column(name = "closed", nullable = false) boolean closed,
        @JdbcTypeCode(SqlTypes.LOCAL_TIME) @Column(name = "opens_at") LocalTime opensAt,
        @JdbcTypeCode(SqlTypes.LOCAL_TIME) @Column(name = "closes_at") LocalTime closesAt
) {
    private static final String CLOSED = "CLOSED";
    private static final Pattern INTERVAL =
            Pattern.compile("(\\d{1,2}:\\d{2})\\s*[-–—]\\s*(\\d{1,2}:\\d{2})");

    /** Parses {@code HH:mm-HH:mm} or {@code CLOSED}. */
    public static DailyHours parse(String text) {
        String value = text == null ? "" : text.strip();
        if (CLOSED.equalsIgnoreCase(value)) {
            return new DailyHours(true, null, null);
        }
        Matcher matcher = INTERVAL.matcher(value);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Expected HH:mm-HH:mm or CLOSED");
        }
        LocalTime opensAt = parseTime(matcher.group(1));
        LocalTime closesAt = "24:00".equals(matcher.group(2)) ? LocalTime.MIDNIGHT : parseTime(matcher.group(2));
        if (!opensAt.isBefore(closesAt) && !closesAt.equals(LocalTime.MIDNIGHT)) {
            throw new IllegalArgumentException("Opening time must be before closing time");
        }
        return new DailyHours(false, opensAt, closesAt);
    }

    public String format() {
        return closed ? CLOSED : opensAt + "-" + closesAt;
    }

    private static LocalTime parseTime(String value) {
        try {
            return LocalTime.parse(value.length() == 4 ? "0" + value : value);
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Invalid time: " + value, exception);
        }
    }
}
