package sportspot.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import sportspot.booking.CalendarEntryRepository;
import sportspot.events.CommunityEventService;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class LifecycleSchedulerTest {
    @Test
    void springRunsBothExpiryChecksRepeatedlyWithConfiguredDelay() {
        Instant cutoff = Instant.parse("2027-01-15T07:00:00Z");
        var bookings = mock(CalendarEntryRepository.class);
        var events = mock(CommunityEventService.class);

        try (var context = new AnnotationConfigApplicationContext()) {
            TestPropertyValues.of("sportspot.lifecycle.check-delay=PT0.1S").applyTo(context);
            context.registerBean(CalendarEntryRepository.class, () -> bookings);
            context.registerBean(CommunityEventService.class, () -> events);
            context.registerBean(Clock.class, () -> Clock.fixed(cutoff, ZoneOffset.UTC));
            context.register(LifecycleScheduler.class);
            context.refresh();

            verify(bookings, timeout(5_000).atLeast(2)).expirePendingBookings(cutoff);
            verify(events, timeout(5_000).atLeast(2)).expireFinishedEvents(cutoff);
        }
    }
}
