package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.MyTripResponse;
import com.acrist.happytrip.service.TripService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/users/me/trips")
@RequiredArgsConstructor
public class MyTripsController {

    private final TripService tripService;

    @GetMapping
    public List<MyTripResponse> list(Principal principal){
        return tripService.findMyTrips(principal.getName())
                .stream().map(MyTripResponse::from)
                .toList();
    }
}
