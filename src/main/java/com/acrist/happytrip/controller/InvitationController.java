package com.acrist.happytrip.controller;

import com.acrist.happytrip.service.TripInvitationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("api/v1/invitations")
@RequiredArgsConstructor
public class InvitationController {

    private final TripInvitationService tripInvitationService;

    @GetMapping("/{token}")
    public TripInvitationService.InvitationPreview preview(@PathVariable String token) {
        return tripInvitationService.preview(token);
    }

    @PostMapping("/{token}/accept")
    public AcceptedInvitation accept(@PathVariable String token, Principal principal){
        UUID tripId = tripInvitationService.accept(token, principal.getName());

        return new AcceptedInvitation(tripId);
    }

    public record AcceptedInvitation(UUID tripId){}
}
