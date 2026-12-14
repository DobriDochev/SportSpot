package sportspot.config;

import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import sportspot.booking.CalendarEntryRepository;
import sportspot.events.CommunityEventService;

import java.time.Clock;
import java.time.Instant;

@Component
@EnableScheduling
public class LifecycleScheduler {
    private final CalendarEntryRepository calendarEntries;
    private final CommunityEventService communityEvents;
    private final Clock clock;

    public LifecycleScheduler(CalendarEntryRepository calendarEntries, CommunityEventService communityEvents,
                              Clock clock) {
        this.calendarEntries = calendarEntries;
        this.communityEvents = communityEvents;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${sportspot.lifecycle.check-delay:PT1M}")
    @Transactional
    public void expireEntries() {
        Instant now = clock.instant();
        calendarEntries.expirePendingBookings(now);
        communityEvents.expireFinishedEvents(now);
    }
}
