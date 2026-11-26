package com.acrist.happytrip.controller;

import com.acrist.happytrip.repository.UserRepository;
import com.acrist.happytrip.service.TripInvitationService;
import com.acrist.happytrip.service.TripInvitationService.CreatedInvitation;
import com.acrist.happytrip.service.TripInvitationService.InvitationPreview;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/invitations")
@RequiredArgsConstructor
public class TripInvitationController {

    private final TripInvitationService tripInvitationService;

    @PostMapping
    public ResponseEntity<CreatedInvitation> create(
            @PathVariable UUID tripId,
            Principal principal
    ) {
        CreatedInvitation invitation = tripInvitationService
                .create(principal.getName(), tripId);

        return ResponseEntity.status(HttpStatus.CREATED).body(invitation);
    }

    @DeleteMapping("/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(
            @PathVariable UUID tripId,
            @PathVariable UUID invitationId,
            Principal principal
    ){
        tripInvitationService.revoke(tripId, invitationId, principal.getName());
    }
}
