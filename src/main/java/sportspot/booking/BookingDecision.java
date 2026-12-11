package sportspot.booking;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum BookingDecision {
    CONFIRMED,
    REJECTED;

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static BookingDecision fromJson(String decision) {
        return valueOf(decision);
    }
}
