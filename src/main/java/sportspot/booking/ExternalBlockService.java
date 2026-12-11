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

import java.time.Instant;
import java.util.UUID;

@Service
@PreAuthorize("hasRole('OWNER')")
public class ExternalBlockService {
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
        if (!endAt.isAfter(startAt)) {
            throw new BusinessRuleException("INVALID_BLOCK_INTERVAL",
                    "The block end must be after its start", HttpStatus.BAD_REQUEST);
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
