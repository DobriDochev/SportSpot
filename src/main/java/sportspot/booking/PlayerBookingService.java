package sportspot.booking;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;
import sportspot.identity.model.Role;
import sportspot.identity.service.CurrentAccountAccess;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@PreAuthorize("hasRole('PLAYER')")
public class PlayerBookingService {
    private static final int NANOS_PER_MICROSECOND = 1_000;
    private static final long SLOT_MINUTES = 30L;
    private static final long MIN_BOOKING_MINUTES = 60L;

    private final CalendarEntryRepository entries;
    private final FacilityRepository facilities;
    private final CurrentAccountAccess currentAccountAccess;
    private final Clock clock;
    private final Duration pendingTtl;

    public PlayerBookingService(CalendarEntryRepository entries,
                                FacilityRepository facilities,
                                CurrentAccountAccess currentAccountAccess,
                                Clock clock,
                                @Value("${sportspot.booking.pending-ttl}") Duration pendingTtl) {
        this.entries = entries;
        this.facilities = facilities;
        this.currentAccountAccess = currentAccountAccess;
        this.clock = clock;
        this.pendingTtl = pendingTtl;
    }

    @Transactional
    public CalendarEntry createPendingBooking(UUID facilityId, Instant startAt, Instant endAt) {
        UUID playerId = currentAccountAccess.requireActiveRole(Role.PLAYER).getId();

        Facility facility = facilities.findById(facilityId)
                .orElseThrow(() -> new ResourceNotFoundException("FACILITY_NOT_FOUND", "Facility not found"));

        if (!facility.isActive() || !"MANAGED".equalsIgnoreCase(facility.getManagementType())) {
            throw new BusinessRuleException(
                    "FACILITY_NOT_MANAGED",
                    "Bookings can only be submitted for active MANAGED facilities",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new BusinessRuleException(
                    "INVALID_BOOKING_INTERVAL",
                    "Provide valid start and end timestamps with end time after start time",
                    HttpStatus.BAD_REQUEST
            );
        }

        if (startAt.getNano() % NANOS_PER_MICROSECOND != 0 || endAt.getNano() % NANOS_PER_MICROSECOND != 0) {
            throw new BusinessRuleException(
                    "INVALID_TIME_PRECISION",
                    "Timestamps must have microsecond precision",
                    HttpStatus.BAD_REQUEST
            );
        }

        Duration duration = Duration.between(startAt, endAt);
        if (duration.toMinutes() < MIN_BOOKING_MINUTES
                || duration.toMinutes() % SLOT_MINUTES != 0
                || Duration.ofMinutes(duration.toMinutes()).compareTo(duration) != 0) {
            throw new BusinessRuleException(
                    "INVALID_BOOKING_INTERVAL",
                    "Booking duration must be at least 60 minutes in 30-minute increments",
                    HttpStatus.BAD_REQUEST
            );
        }

        try {
            CalendarEntryValidator validator = new CalendarEntryValidator(clock, id -> true);
            validator.validate(facilityId, startAt, endAt);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException("INVALID_BOOKING_INTERVAL", ex.getMessage(), HttpStatus.BAD_REQUEST);
        }

        Instant now = Instant.now(clock);
        Instant defaultExpiry = now.plus(pendingTtl);
        Instant expiresAt = startAt.isBefore(defaultExpiry) ? startAt : defaultExpiry;

        CalendarEntry booking = CalendarEntry.pendingBooking(facilityId, playerId, startAt, endAt, expiresAt);

        try {
            return entries.saveAndFlush(booking);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "23P01".equals(violation.getSQLState())) {
                throw new BusinessRuleException(
                        "CALENDAR_OVERLAP",
                        "The interval overlaps an active calendar entry",
                        HttpStatus.CONFLICT
                );
            }
            throw exception;
        }
    }
}
