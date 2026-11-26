package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.CreateScheduleItemRequest;
import com.acrist.happytrip.dto.ScheduleItemResponse;
import com.acrist.happytrip.dto.UpdateScheduleItemRequest;
import com.acrist.happytrip.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/schedule")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @GetMapping
    public List<ScheduleItemResponse> list(
            @PathVariable UUID tripId,
            Principal principal
    ) {
        return scheduleService.list(tripId, principal.getName());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ScheduleItemResponse create(
            @PathVariable UUID tripId,
            @Valid @RequestBody CreateScheduleItemRequest request,
            Principal principal
    ) {
        return scheduleService.create(tripId, principal.getName(), request);
    }

    @PatchMapping("/{itemId}")
    public ScheduleItemResponse update(
            @PathVariable UUID tripId,
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateScheduleItemRequest request,
            Principal principal
    ) {
        return scheduleService.update(
                tripId, itemId, principal.getName(), request
        );
    }

    @DeleteMapping("/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID tripId,
            @PathVariable UUID itemId,
            Principal principal
    ) {
        scheduleService.delete(tripId, itemId, principal.getName());
    }
}
