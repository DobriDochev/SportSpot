package sportspot.catalog.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpeningHoursTest {

    @ParameterizedTest
    @CsvSource({
            "08:00 - 22:00, 08:00-22:00",
            "9:00-17:30, 09:00-17:30",
            "00:00-24:00, 00:00-00:00",
            "monday: 09:00-17:00; SUNDAY: closed, MONDAY: 09:00-17:00; SUNDAY: CLOSED"
    })
    void parsesAndFormatsSupportedText(String text, String expected) {
        assertEquals(expected, OpeningHours.format(OpeningHours.parse(text)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "whenever", "08:00", "25:00-26:00", "08:60-10:00", "22:00-08:00", "10:00-10:00",
            "FUNDAY: 08:00-10:00", "MONDAY", "MONDAY: 08:00-10:00; MONDAY: CLOSED", "08:00-10:00 maybe"})
    void rejectsAnythingThatIsNotATimeInterval(String text) {
        assertFalse(OpeningHours.isValid(text));
    }

    @Test
    void storesTimesAndTreatsNoHoursAsUnspecified() {
        assertEquals(new DailyHours(false, LocalTime.of(8, 0), LocalTime.of(22, 0)),
                OpeningHours.parse("08:00-22:00").get(DayOfWeek.FRIDAY));
        assertNull(OpeningHours.format(Map.of()));
    }
}
