package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.Comment;

import java.time.Instant;
import java.util.UUID;

public record CommentResponse(
        UUID id,
        String text,
        UUID authorId,
        String authorDisplayName,
        Instant createdAt
) {
    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getText(),
                comment.getAuthor().getId(),
                comment.getAuthor().getDisplayName(),
                comment.getCreatedAt()
        );
    }
}
