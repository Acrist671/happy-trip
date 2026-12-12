package com.acrist.happytrip.dto;

import com.acrist.happytrip.data.Event;
import com.acrist.happytrip.data.EventMember;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EventResponse(
        UUID id,
        UUID organizerId,
        String title,
        String venue,
        Double latitude,
        Double longitude,
        Instant startsAt,
        String timeZone,
        String description,
        String url,
        BigDecimal estimatedCost,
        String currency,
        Event.Status status,
        int memberCount,
        List<Member> members
) {
    public static EventResponse from(Event event, List<EventMember> memberships, Instant now) {
        List<Member> members = memberships.stream()
                .map(membership -> new Member(membership.getUser().getId(), membership.getUser().getDisplayName()))
                .toList();
        return new EventResponse(
                event.getId(), event.getOrganizer().getId(),
                event.getTitle(), event.getVenue(), event.getLatitude(), event.getLongitude(),
                event.getStartsAt(), event.getTimeZone(),
                event.getDescription(), event.getUrl(), event.getEstimatedCost(), event.getCurrency(),
                event.statusAt(now), members.size(), members
        );
    }

    public record Member(UUID userId, String displayName) {
    }

    public record Summary(UUID id, UUID organizerId, String title, String venue,
                          Instant startsAt, String timeZone, Event.Status status) {
        public static Summary from(Event event, Instant now) {
            return new Summary(event.getId(), event.getOrganizer().getId(), event.getTitle(),
                    event.getVenue(), event.getStartsAt(), event.getTimeZone(), event.statusAt(now));
        }
    }
}
