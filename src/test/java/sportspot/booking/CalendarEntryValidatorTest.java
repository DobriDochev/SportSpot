package sportspot.booking;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalendarEntryValidatorTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-12T15:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

    @Test
    void shouldPassWhenIntervalIsValidInFutureAndFacilityIsManaged() {
        CalendarEntryValidator validator = new CalendarEntryValidator(FIXED_CLOCK, id -> true);
        UUID facilityId = UUID.randomUUID();
        Instant start = FIXED_NOW.plusSeconds(3600);
        Instant end = FIXED_NOW.plusSeconds(7200);

        assertDoesNotThrow(() -> validator.validate(facilityId, start, end));
    }

    @Test
    void shouldFailWhenStartIsNotBeforeEnd() {
        CalendarEntryValidator validator = new CalendarEntryValidator(FIXED_CLOCK, id -> true);
        UUID facilityId = UUID.randomUUID();
        Instant sameTime = FIXED_NOW.plusSeconds(3600);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(facilityId, sameTime, sameTime));
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(facilityId, sameTime.plusSeconds(600), sameTime)
        );
    }

    @Test
    void shouldFailWhenStartIsInPastOrNow() {
        CalendarEntryValidator validator = new CalendarEntryValidator(FIXED_CLOCK, id -> true);
        UUID facilityId = UUID.randomUUID();

        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(facilityId, FIXED_NOW, FIXED_NOW.plusSeconds(3600))
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(facilityId, FIXED_NOW.minusSeconds(10), FIXED_NOW.plusSeconds(3600))
        );
    }

    @Test
    void shouldFailWhenFacilityIsNotManaged() {
        CalendarEntryValidator validator = new CalendarEntryValidator(FIXED_CLOCK, id -> false);
        UUID facilityId = UUID.randomUUID();
        Instant start = FIXED_NOW.plusSeconds(3600);
        Instant end = FIXED_NOW.plusSeconds(7200);

        assertThrows(IllegalArgumentException.class, () -> validator.validate(facilityId, start, end));
    }
}
