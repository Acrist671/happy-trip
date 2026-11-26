package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.Idea;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record IdeaResponse(
        UUID id,
        String title,
        String description,
        BigDecimal estimatedCost,
        String currency,
        String url,
        UUID authorId,
        String authorDisplayName,
        Instant createdAt,
        long voteCount,
        boolean votedByMe,
        boolean scheduled
) {
    public static IdeaResponse from(
            Idea idea,
            long voteCount,
            boolean votedByMe,
            boolean scheduled) {
        return new IdeaResponse(
                idea.getId(),
                idea.getTitle(),
                idea.getDescription(),
                idea.getEstimatedCost(),
                idea.getCurrency(),
                idea.getUrl(),
                idea.getAuthor().getId(),
                idea.getAuthor().getDisplayName(),
                idea.getCreatedAt(),
                voteCount,
                votedByMe,
                scheduled
        );
    }
}
