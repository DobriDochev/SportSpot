package sportspot.booking;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/facilities")
public class PublicCalendarController {

    private final PublicCalendarService publicCalendarService;

    public PublicCalendarController(PublicCalendarService publicCalendarService) {
        this.publicCalendarService = publicCalendarService;
    }

    @GetMapping("/{facilityId}/calendar")
    public ResponseEntity<FacilityCalendarResponse> getFacilityCalendar(
            @PathVariable UUID facilityId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to
    ) {
        FacilityCalendarResponse response = publicCalendarService.getPublicCalendar(facilityId, from, to);
        return ResponseEntity.ok(response);
    }
}
