package com.acrist.happytrip.controller;

import com.acrist.happytrip.dto.CommentResponse;
import com.acrist.happytrip.dto.CreateCommentRequest;
import com.acrist.happytrip.service.CommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/ideas/{ideaId}/comments")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CommentResponse create(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            @Valid @RequestBody CreateCommentRequest request,
            Principal principal
    ){
        return commentService.create(
                tripId, ideaId, principal.getName(), request.text()
        );
    }

    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            @PathVariable UUID commentId,
            Principal principal
    ){
        commentService.delete(tripId, ideaId, commentId, principal.getName());
    }

    @GetMapping
    public List<CommentResponse> list(
            @PathVariable UUID tripId,
            @PathVariable UUID ideaId,
            Principal principal
    ){
        return commentService.list(tripId, ideaId, principal.getName());
    }
}
