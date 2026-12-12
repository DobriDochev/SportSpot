package sportspot.booking;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
public class BookingDecisionController {
    private final BookingDecisionService bookings;

    public BookingDecisionController(BookingDecisionService bookings) {
        this.bookings = bookings;
    }

    @PatchMapping("/api/v1/owner/bookings/{id}")
    public DecisionResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request) {
        bookings.decide(id, request.decision());
        
        return new DecisionResponse(id, request.decision());
    }
    @GetMapping("/api/v1/owner/bookings/pending")
    public List<CalendarEntry> pending() {
        return bookings.findPendingBookings();
    }

    public record DecisionRequest(@NotNull BookingDecision decision) {}

    public record DecisionResponse(UUID bookingId, BookingDecision status) {}
}
