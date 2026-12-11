package sportspot.booking;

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
public class BookingDecisionService {
    private final CalendarEntryRepository entries;
    private final ManagedFacilityAccess access;

    public BookingDecisionService(CalendarEntryRepository entries, ManagedFacilityAccess access) {
        this.entries = entries;
        this.access = access;
    }

    @PreAuthorize("hasRole('OWNER')")
    @Transactional
    public void decide(UUID bookingId, BookingDecision decision) {
        UUID ownerId = access.requireActiveOwner();
        CalendarEntry booking = entries.findBookingForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("BOOKING_NOT_FOUND", "Booking not found"));
        access.lockOwnedFacility(booking.getFacilityId(), ownerId);
        Instant expiresAt = booking.getExpiresAt();
        if (!"PENDING".equals(booking.getStatus()) || (expiresAt != null && !expiresAt.isAfter(Instant.now()))) {
            throw new BusinessRuleException("BOOKING_NOT_PENDING",
                    "Only unexpired pending bookings can be decided", HttpStatus.CONFLICT);
        }
        booking.decide(decision);
    }
}
