package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.TransferOrganizerRequest;
import com.acrist.happytrip.dto.TripMemberResponse;
import com.acrist.happytrip.service.TripService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}")
@RequiredArgsConstructor
public class TripMemberController {

    private final TripService tripService;

    @GetMapping("/members")
    public List<TripMemberResponse> list(@PathVariable UUID tripId, Principal principal) {
        return tripService.listMembers(tripId, principal.getName());
    }

    @PostMapping("/organizer/transfer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transfer(
            @PathVariable UUID tripId,
            @Valid @RequestBody TransferOrganizerRequest request,
            Principal principal
    ) {
        tripService.transferOrganizer(tripId, principal.getName(), request.userId());
    }

    @DeleteMapping("/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@PathVariable UUID tripId, Principal principal) {
        tripService.leaveTrip(tripId, principal.getName());
    }
}
