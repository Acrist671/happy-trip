package com.acrist.happytrip.service;

import com.acrist.happytrip.data.Event;
import com.acrist.happytrip.data.EventInvitation;
import com.acrist.happytrip.data.EventMember;
import com.acrist.happytrip.data.User;
import com.acrist.happytrip.exception.ConflictException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.EventInvitationRepository;
import com.acrist.happytrip.repository.EventMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EventInvitationService {

    private final EventService eventService;
    private final EventInvitationRepository invitationRepository;
    private final EventMemberRepository memberRepository;

    @Transactional
    public CreatedInvitation create(UUID eventId, String email) {
        Event event = eventService.lockForOrganizer(eventId, email);
        Instant now = eventService.now();
        EventService.requireUpcoming(event, now);
        if (invitationRepository.findActiveByEventId(eventId, now).isPresent()) {
            throw new ConflictException("У мероприятия уже есть действующее приглашение");
        }
        String token = InvitationTokens.generate();
        EventInvitation invitation = invitationRepository.save(
                new EventInvitation(event, InvitationTokens.hash(token), now, event.getStartsAt())
        );
        return new CreatedInvitation(invitation.getId(), token, invitation.getExpiresAt());
    }

    @Transactional(readOnly = true)
    public Optional<ActiveInvitation> findActive(UUID eventId, String email) {
        eventService.requireOrganizer(eventId, email);
        return invitationRepository.findActiveByEventId(eventId, eventService.now())
                .map(invitation -> new ActiveInvitation(invitation.getId(), invitation.getExpiresAt()));
    }

    @Transactional(readOnly = true)
    public InvitationPreview preview(String token) {
        Instant now = eventService.now();
        EventInvitation invitation = requireActiveByTokenHash(InvitationTokens.hash(token), now);
        Event event = invitation.getEvent();
        return new InvitationPreview(event.getTitle(), event.getVenue(), event.getStartsAt(), event.getTimeZone(),
                event.getDescription(), event.getUrl(), event.getEstimatedCost(), event.getCurrency(),
                event.statusAt(now), invitation.getExpiresAt());
    }

    @Transactional
    public UUID accept(String token, String email) {
        String tokenHash = InvitationTokens.hash(token);
        UUID eventId = invitationRepository.findEventIdByTokenHash(tokenHash)
                .orElseThrow(EventInvitationService::invalidInvitation);
        Event event = eventService.lock(eventId);
        Instant now = eventService.now();
        requireActiveByTokenHash(tokenHash, now);
        EventService.requireUpcoming(event, now);

        User user = eventService.requireUser(email);
        if (!event.getOrganizer().getId().equals(user.getId())
                && !memberRepository.existsByEvent_IdAndUser_Id(eventId, user.getId())) {
            memberRepository.save(new EventMember(event, user));
        }
        return eventId;
    }

    @Transactional
    public void revoke(UUID eventId, UUID invitationId, String email) {
        eventService.lockForOrganizer(eventId, email);
        EventInvitation invitation = invitationRepository.findById(invitationId)
                .filter(candidate -> candidate.getEvent().getId().equals(eventId))
                .orElseThrow(EventInvitationService::invalidInvitation);
        invitation.revoke(eventService.now());
    }

    private EventInvitation requireActiveByTokenHash(String tokenHash, Instant now) {
        return invitationRepository.findByTokenHash(tokenHash)
                .filter(invitation -> invitation.isActiveAt(now))
                .orElseThrow(EventInvitationService::invalidInvitation);
    }

    private static NotFoundException invalidInvitation() {
        return new NotFoundException("Приглашение не найдено или истекло");
    }

    public record CreatedInvitation(UUID id, String token, Instant expiresAt) {
    }

    public record ActiveInvitation(UUID id, Instant expiresAt) {
    }

    public record InvitationPreview(String title, String venue, Instant startsAt, String timeZone,
                                    String description, String url, BigDecimal estimatedCost, String currency,
                                    Event.Status status, Instant expiresAt) {
    }
}
