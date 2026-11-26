package com.acrist.happytrip.controller;

import com.acrist.happytrip.data.Trip;
import com.acrist.happytrip.dto.CreateTripRequest;
import com.acrist.happytrip.dto.TripResponse;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.service.TripService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips")
@RequiredArgsConstructor
public class TripController {

    private final TripService tripService;

    @PostMapping
    public ResponseEntity<TripResponse> create(
            @Valid @RequestBody CreateTripRequest request,
            Principal principal
    ){
        Trip trip = tripService.createTrip(
                principal.getName(),
                request.title(),
                request.city(),
                request.timeZone(),
                request.startDate(),
                request.endDate()
        );

        URI location =URI.create("/api/v1/trips/" + trip.getId());
        return ResponseEntity.created(location).body(TripResponse.from(trip));
    }

    @GetMapping("/{tripId}")
    public TripResponse get(
            @PathVariable UUID tripId,
            Principal principal
    ){
        return tripService.findTripForUser(tripId, principal.getName())
                .map(TripResponse::from)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
    }

    @PatchMapping("/{tripId}")
    public TripResponse update(
            @PathVariable UUID tripId,
            @RequestBody ObjectNode patch,
            Principal principal
    ) {
        return TripResponse.from(tripService.updateTrip(tripId, principal.getName(), patch));
    }

    @DeleteMapping("/{tripId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID tripId, Principal principal) {
        tripService.deleteTrip(tripId, principal.getName());
    }
}
