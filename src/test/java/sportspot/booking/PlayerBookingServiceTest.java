package sportspot.booking;

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.repository.FacilityRepository;
import sportspot.identity.model.AppUser;
import sportspot.identity.model.Role;
import sportspot.identity.service.CurrentAccountAccess;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerBookingServiceTest {
    @Mock
    private CalendarEntryRepository entries;

    @Mock
    private FacilityRepository facilities;

    @Mock
    private CurrentAccountAccess accounts;

    @ParameterizedTest
    @CsvSource({"30, 60, 30", "45, 60, 45", "30, 15, 15", "30, 30, 30"})
    void pendingBookingExpiresAtEarlierOfConfiguredDeadlineAndStart(
            long ttlMinutes, long minutesUntilStart, long expectedExpiryMinutes) {
        Instant now = Instant.parse("2027-01-15T07:00:00Z");
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        var service = new PlayerBookingService(entries, facilities, accounts, clock, Duration.ofMinutes(ttlMinutes));
        UUID facilityId = UUID.randomUUID();
        var player = AppUser.builder().id(UUID.randomUUID()).build();
        Facility facility = mock(Facility.class);
        when(accounts.requireActiveRole(Role.PLAYER)).thenReturn(player);
        when(facilities.findById(facilityId)).thenReturn(Optional.of(facility));
        when(facility.isActive()).thenReturn(true);
        when(facility.getManagementType()).thenReturn("MANAGED");
        when(entries.saveAndFlush(any(CalendarEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Instant startAt = now.plus(Duration.ofMinutes(minutesUntilStart));

        CalendarEntry booking = service.createPendingBooking(facilityId, startAt, startAt.plus(Duration.ofHours(1)));

        assertEquals("PENDING", booking.getStatus());
        assertEquals(now.plus(Duration.ofMinutes(expectedExpiryMinutes)), booking.getExpiresAt());
    }
}
