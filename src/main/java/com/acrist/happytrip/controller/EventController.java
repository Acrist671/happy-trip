package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.CreateEventRequest;
import com.acrist.happytrip.dto.EventResponse;
import com.acrist.happytrip.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class EventController {

    private final EventService eventService;

    @PostMapping("/events")
    public ResponseEntity<EventResponse> create(@Valid @RequestBody CreateEventRequest request, Principal principal) {
        EventResponse event = eventService.create(principal.getName(), request);
        return ResponseEntity.created(URI.create("/api/v1/events/" + event.id())).body(event);
    }

    @GetMapping("/events/{eventId}")
    public EventResponse get(@PathVariable UUID eventId, Principal principal) {
        return eventService.get(eventId, principal.getName());
    }

    @GetMapping("/users/me/events")
    public List<EventResponse.Summary> list(Principal principal) {
        return eventService.list(principal.getName());
    }

    @PatchMapping("/events/{eventId}")
    public EventResponse update(@PathVariable UUID eventId, @RequestBody ObjectNode patch, Principal principal) {
        return eventService.update(eventId, principal.getName(), patch);
    }

    @PostMapping("/events/{eventId}/complete")
    public EventResponse complete(@PathVariable UUID eventId, Principal principal) {
        return eventService.complete(eventId, principal.getName());
    }

    @PostMapping("/events/{eventId}/cancel")
    public EventResponse cancel(@PathVariable UUID eventId, Principal principal) {
        return eventService.cancel(eventId, principal.getName());
    }
}
