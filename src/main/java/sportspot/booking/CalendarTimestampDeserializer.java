package sportspot.booking;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;

import java.io.IOException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

public class CalendarTimestampDeserializer extends JsonDeserializer<Instant> {
    @Override
    public Instant deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        if (parser.hasToken(JsonToken.VALUE_STRING)) {
            String value = parser.getText();
            try {
                var timestamp = OffsetDateTime.parse(value);
                if (value.charAt(4) == '-' && timestamp.getYear() >= 1 && timestamp.getYear() <= 9999) {
                    return timestamp.toInstant();
                }
            } catch (DateTimeParseException ignored) {
                // Return the same format error without including the submitted value.
            }
        }
        return context.reportInputMismatch(Instant.class,
                "Expected an ISO 8601 date and time with a UTC offset and a four-digit year");
    }
}
