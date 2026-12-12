package sportspot.booking;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

@Component
public class CalendarEntryValidator {

    private final Clock clock;
    private final Predicate<UUID> managedFacilityExists;

    public CalendarEntryValidator() {
        this(Clock.systemUTC(), facilityId -> true);
    }

    public CalendarEntryValidator(Clock clock, Predicate<UUID> managedFacilityExists) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.managedFacilityExists = Objects.requireNonNull(
                managedFacilityExists,
                "managedFacilityExists must not be null"
        );
    }

    public void validate(UUID facilityId, Instant startAt, Instant endAt) {
        if (facilityId == null) {
            throw new IllegalArgumentException("Facility id must not be null");
        }
        if (startAt == null || endAt == null) {
            throw new IllegalArgumentException("Start and end timestamps must not be null");
        }
        if (!startAt.isBefore(endAt)) {
            throw new IllegalArgumentException("Start time must be before end time");
        }

        Instant now = Instant.now(clock);
        if (!startAt.isAfter(now)) {
            throw new IllegalArgumentException("Calendar entry must be in the future");
        }

        if (!managedFacilityExists.test(facilityId)) {
            throw new IllegalArgumentException("Target facility must exist and be managed");
        }
    }
}
