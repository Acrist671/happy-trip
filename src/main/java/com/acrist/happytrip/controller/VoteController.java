package com.acrist.happytrip.controller;

import com.acrist.happytrip.service.VoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("api/v1/trips/{tripId}/ideas/{ideaId}/votes")
@RequiredArgsConstructor
public class VoteController {

    private final VoteService voteService;

    @PostMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            Principal principal
    ){
        voteService.add(tripId, ideaId, principal.getName());
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            Principal principal
    ){
        voteService.remove(tripId, ideaId, principal.getName());
    }
}
