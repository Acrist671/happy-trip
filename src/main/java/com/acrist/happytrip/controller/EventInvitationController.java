package com.acrist.happytrip.controller;

import com.acrist.happytrip.service.EventInvitationService;
import com.acrist.happytrip.service.EventInvitationService.ActiveInvitation;
import com.acrist.happytrip.service.EventInvitationService.CreatedInvitation;
import com.acrist.happytrip.service.EventInvitationService.InvitationPreview;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class EventInvitationController {

    private final EventInvitationService invitations;

    @PostMapping("/events/{eventId}/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedInvitation create(@PathVariable UUID eventId, Principal principal) {
        return invitations.create(eventId, principal.getName());
    }

    @GetMapping("/events/{eventId}/invitations")
    public ResponseEntity<ActiveInvitation> active(@PathVariable UUID eventId, Principal principal) {
        return ResponseEntity.of(invitations.findActive(eventId, principal.getName()));
    }

    @DeleteMapping("/events/{eventId}/invitations/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID eventId, @PathVariable UUID invitationId, Principal principal) {
        invitations.revoke(eventId, invitationId, principal.getName());
    }

    @GetMapping("/event-invitations/{token}")
    public InvitationPreview preview(@PathVariable String token) {
        return invitations.preview(token);
    }

    @PostMapping("/event-invitations/{token}/accept")
    public AcceptedInvitation accept(@PathVariable String token, Principal principal) {
        return new AcceptedInvitation(invitations.accept(token, principal.getName()));
    }

    public record AcceptedInvitation(UUID eventId) {
    }
}
