package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.CreateIdeaRequest;
import com.acrist.happytrip.dto.IdeaResponse;
import com.acrist.happytrip.service.IdeaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/ideas")
@RequiredArgsConstructor
public class IdeaController {

    private final IdeaService ideaService;

    @PostMapping
    public ResponseEntity<Void> create(
            @PathVariable UUID tripId,
            @RequestBody @Valid CreateIdeaRequest createIdeaRequest,
            Principal principal
    ){
        UUID ideaId = ideaService.create(tripId, principal.getName(), createIdeaRequest);

        URI location = URI.create("/api/v1/trips/" + tripId + "/ideas/" + ideaId);

        return ResponseEntity.created(location).build();
    }

    @GetMapping("/{ideaId}")
    public IdeaResponse get(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            Principal principal
    ){
        return ideaService.get(tripId, ideaId, principal.getName());
    }

    @PatchMapping("/{ideaId}")
    public IdeaResponse update(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            @RequestBody ObjectNode patch,
            Principal principal
    ){
        return ideaService.update(tripId, ideaId, principal.getName(), patch);
    }

    @DeleteMapping("/{ideaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            Principal principal
    ){
        ideaService.delete(tripId, ideaId, principal.getName());
    }

    @GetMapping
    public List<IdeaResponse> list(
            @PathVariable UUID tripId,
            Principal principal
    ){
        return ideaService.list(tripId, principal.getName());
    }
}
