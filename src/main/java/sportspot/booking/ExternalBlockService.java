package sportspot.booking;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sportspot.catalog.service.ManagedFacilityAccess;
import sportspot.common.exception.BusinessRuleException;
import sportspot.common.exception.ResourceNotFoundException;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@PreAuthorize("hasRole('OWNER')")
public class ExternalBlockService {
    private static final int NANOS_PER_MICROSECOND = 1_000;
    private final CalendarEntryRepository entries;
    private final ManagedFacilityAccess access;

    public ExternalBlockService(CalendarEntryRepository entries, ManagedFacilityAccess access) {
        this.entries = entries;
        this.access = access;
    }

    @Transactional
    public CalendarEntry create(UUID facilityId, Instant startAt, Instant endAt,
                                String externalReference) {
        UUID ownerId = access.requireActiveOwner();
        access.lockOwnedFacility(facilityId, ownerId);
        if (startAt == null || endAt == null || !endAt.isAfter(startAt)) {
            throw new BusinessRuleException("INVALID_BLOCK_INTERVAL",
                    "Посочете начало и край на блокировката. Краят трябва да е след началото.", HttpStatus.BAD_REQUEST);
        }
        if (startAt.getNano() % NANOS_PER_MICROSECOND != 0 || endAt.getNano() % NANOS_PER_MICROSECOND != 0) {
            throw new BusinessRuleException("INVALID_TIME_PRECISION",
                    "Посочете времето с точност до микросекунди.", HttpStatus.BAD_REQUEST);
        }
        try {
            CalendarEntryValidator validator = new CalendarEntryValidator(
                    Clock.systemUTC(),
                    id -> {
                        access.lockOwnedFacility(id, ownerId);
                        return true;
                    }
            );
            validator.validate(facilityId, startAt, endAt);
        } catch (IllegalArgumentException ex) {
            throw new BusinessRuleException("INVALID_BLOCK_INTERVAL", ex.getMessage(), HttpStatus.BAD_REQUEST);
        }

        var block = CalendarEntry.externalBlock(facilityId, ownerId, startAt, endAt, externalReference);
        try {
            return entries.saveAndFlush(block);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "23P01".equals(violation.getSQLState())) {
                throw new BusinessRuleException("CALENDAR_OVERLAP",
                        "The interval overlaps an active calendar entry", HttpStatus.CONFLICT);
            }
            throw exception;
        }
    }

    @Transactional
    public void remove(UUID facilityId, UUID blockId) {
        UUID ownerId = access.requireActiveOwner();
        access.lockOwnedFacility(facilityId, ownerId);
        if (entries.deleteActiveExternalBlock(facilityId, blockId) == 0) {
            throw new ResourceNotFoundException("BLOCK_NOT_FOUND", "External block not found");
        }
    }
}
