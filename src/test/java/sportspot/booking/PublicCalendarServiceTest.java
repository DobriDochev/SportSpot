package sportspot.booking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import sportspot.catalog.entity.Facility;
import sportspot.catalog.repository.FacilityRepository;

import java.lang.reflect.Field;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicCalendarServiceTest {

    private static final ZoneId SOFIA = ZoneId.of("Europe/Sofia");

    @Mock
    private FacilityRepository facilityRepository;

    @Mock
    private CalendarEntryRepository calendarEntryRepository;

    private PublicCalendarService service;

    @BeforeEach
    void setUp() {
        service = new PublicCalendarService(facilityRepository, calendarEntryRepository);
    }

    @Test
    void returnsBusyAndFreeSlots_andExcludesRejectedOrExpiredEntries() {
        UUID facilityId = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 12, 14);

        Instant from = day.atTime(8, 0).atZone(SOFIA).toInstant();
        Instant to = day.atTime(12, 0).atZone(SOFIA).toInstant();

        Facility facility = mock(Facility.class);
        when(facility.getId()).thenReturn(facilityId);
        when(facility.getOpeningHours()).thenReturn("Mon-Fri 08:00-12:00");
        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(facility));

        CalendarEntry confirmedBooking = entry(
                facilityId,
                UUID.randomUUID(),
                day.atTime(9, 0).atZone(SOFIA).toInstant(),
                day.atTime(10, 0).atZone(SOFIA).toInstant(),
                "BOOKING",
                "CONFIRMED",
                null
        );

        CalendarEntry activePendingBooking = entry(
                facilityId,
                UUID.randomUUID(),
                day.atTime(10, 0).atZone(SOFIA).toInstant(),
                day.atTime(10, 30).atZone(SOFIA).toInstant(),
                "BOOKING",
                "PENDING",
                Instant.now().plus(Duration.ofHours(2))
        );

        CalendarEntry rejectedBooking = entry(
                facilityId,
                UUID.randomUUID(),
                day.atTime(8, 0).atZone(SOFIA).toInstant(),
                day.atTime(9, 0).atZone(SOFIA).toInstant(),
                "BOOKING",
                "REJECTED",
                null
        );

        CalendarEntry expiredBooking = entry(
                facilityId,
                UUID.randomUUID(),
                day.atTime(11, 0).atZone(SOFIA).toInstant(),
                day.atTime(12, 0).atZone(SOFIA).toInstant(),
                "BOOKING",
                "EXPIRED",
                Instant.now().minus(Duration.ofHours(1))
        );

        when(calendarEntryRepository.findOverlappingEntries(facilityId, from, to))
                .thenReturn(List.of(confirmedBooking, activePendingBooking, rejectedBooking, expiredBooking));

        FacilityCalendarResponse response = service.getPublicCalendar(facilityId, from, to);

        assertEquals(facilityId, response.facilityId());
        assertEquals(2, response.busySlots().size());
        assertTrue(response.busySlots().stream().noneMatch(slot -> "REJECTED".equals(slot.status())));
        assertTrue(response.busySlots().stream().noneMatch(slot -> "EXPIRED".equals(slot.status())));

        assertEquals(3, response.freeSlots().size());
        assertEquals(60L, response.freeSlots().get(0).durationMinutes());
    }

    @Test
    void includesActiveExternalBlockAsBusySlot() {
        UUID facilityId = UUID.randomUUID();
        LocalDate day = LocalDate.of(2026, 12, 14);

        Instant from = day.atTime(8, 0).atZone(SOFIA).toInstant();
        Instant to = day.atTime(11, 0).atZone(SOFIA).toInstant();
        Instant blockStart = day.atTime(9, 0).atZone(SOFIA).toInstant();
        Instant blockEnd = day.atTime(10, 0).atZone(SOFIA).toInstant();

        Facility facility = mock(Facility.class);
        when(facility.getId()).thenReturn(facilityId);
        when(facility.getOpeningHours()).thenReturn("08:00-11:00");
        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(facility));

        CalendarEntry externalBlock = CalendarEntry.externalBlock(
                facilityId,
                UUID.randomUUID(),
                blockStart,
                blockEnd,
                "EXT-123"
        );

        when(calendarEntryRepository.findOverlappingEntries(facilityId, from, to))
                .thenReturn(List.of(externalBlock));

        FacilityCalendarResponse response = service.getPublicCalendar(facilityId, from, to);

        assertEquals(1, response.busySlots().size());
        assertEquals("EXTERNAL_BLOCK", response.busySlots().get(0).kind());
        assertEquals("ACTIVE", response.busySlots().get(0).status());
        assertEquals(blockStart, response.busySlots().get(0).startAt());
        assertEquals(blockEnd, response.busySlots().get(0).endAt());
    }

    @Test
    void returns404WhenFacilityNotFound() {
        UUID facilityId = UUID.randomUUID();
        Instant from = Instant.parse("2026-12-14T08:00:00Z");
        Instant to = Instant.parse("2026-12-14T10:00:00Z");

        when(facilityRepository.findById(facilityId)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.getPublicCalendar(facilityId, from, to)
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @ParameterizedTest
    @CsvSource({
            "2027-01-15, 2027-01-15T06:00:00Z, 2027-01-15T10:00:00Z",
            "2027-07-15, 2027-07-15T05:00:00Z, 2027-07-15T09:00:00Z"
    })
    void convertsSofiaOpeningHoursToUtc(String date, String expectedOpen, String expectedClose) {
        UUID facilityId = UUID.randomUUID();
        Facility facility = mock(Facility.class);
        when(facility.getId()).thenReturn(facilityId);
        when(facility.getOpeningHours()).thenReturn("08:00-12:00");
        when(facilityRepository.findById(facilityId)).thenReturn(Optional.of(facility));
        Instant from = Instant.parse(date + "T00:00:00Z");
        Instant to = Instant.parse(date + "T13:00:00Z");
        when(calendarEntryRepository.findOverlappingEntries(facilityId, from, to)).thenReturn(List.of());

        var freeSlots = service.getPublicCalendar(facilityId, from, to).freeSlots();

        assertEquals(7, freeSlots.size());
        assertEquals(Instant.parse(expectedOpen), freeSlots.getFirst().startAt());
        assertEquals(Instant.parse(expectedClose), freeSlots.getLast().endAt());
    }

    @Test
    void returns400WhenFromIsAfterOrEqualToTo() {
        UUID facilityId = UUID.randomUUID();
        Instant t1 = Instant.parse("2026-12-14T10:00:00Z");
        Instant t2 = Instant.parse("2026-12-14T08:00:00Z");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.getPublicCalendar(facilityId, t1, t2)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    private static CalendarEntry entry(
            UUID facilityId,
            UUID createdBy,
            Instant startAt,
            Instant endAt,
            String kind,
            String status,
            Instant expiresAt
    ) {
        try {
            var ctor = CalendarEntry.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            CalendarEntry entity = ctor.newInstance();
            setField(entity, "id", UUID.randomUUID());
            setField(entity, "facilityId", facilityId);
            setField(entity, "createdBy", createdBy);
            setField(entity, "startAt", startAt);
            setField(entity, "endAt", endAt);
            setField(entity, "kind", kind);
            setField(entity, "status", status);
            setField(entity, "expiresAt", expiresAt);
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Failed to create test CalendarEntry", e);
        }
    }

    private static void setField(Object target, String fieldName, Object value) throws ReflectiveOperationException {
        Field field = CalendarEntry.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
