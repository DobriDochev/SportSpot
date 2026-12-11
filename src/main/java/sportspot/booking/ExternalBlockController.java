package sportspot.booking;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sportspot.common.validation.TextCharacters;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/owner/facilities/{facilityId}/blocks")
public class ExternalBlockController {
    private final ExternalBlockService blocks;

    public ExternalBlockController(ExternalBlockService blocks) {
        this.blocks = blocks;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BlockResponse create(@PathVariable UUID facilityId, @Valid @RequestBody CreateBlockRequest request) {
        var block = blocks.create(facilityId, request.startAt(), request.endAt(),
                request.externalReference());
        return new BlockResponse(block.getId(), block.getFacilityId(), block.getStartAt(), block.getEndAt(),
                block.getStatus(), block.getExternalReference());
    }

    @DeleteMapping("/{blockId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable UUID facilityId, @PathVariable UUID blockId) {
        blocks.remove(facilityId, blockId);
    }

    public record CreateBlockRequest(
            @NotNull @JsonDeserialize(using = CalendarTimestampDeserializer.class) Instant startAt,
            @NotNull @JsonDeserialize(using = CalendarTimestampDeserializer.class) Instant endAt,
            @Size(max = 255) @TextCharacters String externalReference
    ) {}

    public record BlockResponse(UUID blockId, UUID facilityId, Instant startAt, Instant endAt, String status,
                                String externalReference) {}
}
