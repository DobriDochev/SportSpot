package sportspot.events;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
public class CommunityEventController {

    private final CommunityEventService communityEventService;

    @PostMapping("/api/v1/events")
    @PreAuthorize("hasRole('PLAYER')")
    public ResponseEntity<CreateCommunityEventResponse> createEvent(
            @Valid @RequestBody CreateCommunityEventRequest request,
            Authentication authentication
    ) {
        UUID organizerId = extractUserId(authentication);
        CreateCommunityEventResponse created = communityEventService.createEvent(organizerId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/api/v1/invites/{token}")
    public ResponseEntity<PublicCommunityEventResponse> getInvite(@PathVariable("token") String token) {
        PublicCommunityEventResponse response = communityEventService.getPublicEventByToken(token);
        return ResponseEntity.ok(response);
    }

    private UUID extractUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Изисква се вход");
        }
        String subject = null;
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            subject = jwt.getSubject();
        } else if (authentication.getName() != null && !authentication.getName().isBlank()) {
            subject = authentication.getName();
        }
        if (subject == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Липсва идентификатор на потребителя");
        }
        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Невалиден идентификатор на потребителя");
        }
    }
}
