package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.ScheduleItem;
import jakarta.persistence.criteria.CriteriaBuilder;

import java.time.Instant;
import java.util.UUID;

public record ScheduleItemResponse(
        UUID id,
        UUID ideaId,
        String ideaTitle,
        Instant startsAt,
        Instant endsAt
) {
    public static ScheduleItemResponse from(ScheduleItem item){
        return new ScheduleItemResponse(
                item.getId(),
                item.getIdea().getId(),
                item.getIdea().getTitle(),
                item.getStartsAt(),
                item.getEndsAt()
        );
    }
}
