package sportspot.booking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
public class PlayerBookingController {
    private final PlayerBookingService bookingService;

    public PlayerBookingController(PlayerBookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/api/v1/facilities/{id}/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(@PathVariable UUID id, @Valid @RequestBody CreateBookingRequest request) {
        CalendarEntry created = bookingService.createPendingBooking(
                id,
                request.startAt(),
                request.endAt()
        );
        return new BookingResponse(
                created.getId(),
                created.getFacilityId(),
                created.getStartAt(),
                created.getEndAt(),
                created.getStatus(),
                created.getExpiresAt()
        );
    }

    public record CreateBookingRequest(
            @NotNull Instant startAt,
            @NotNull Instant endAt
    ) {}

    public record BookingResponse(
            UUID bookingId,
            UUID facilityId,
            Instant startAt,
            Instant endAt,
            String status,
            Instant expiresAt
    ) {}
}
