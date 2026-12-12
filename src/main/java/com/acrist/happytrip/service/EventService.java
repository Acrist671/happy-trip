package com.acrist.happytrip.service;

import com.acrist.happytrip.data.Event;
import com.acrist.happytrip.data.EventMember;
import com.acrist.happytrip.data.User;
import com.acrist.happytrip.dto.CreateEventRequest;
import com.acrist.happytrip.dto.EventResponse;
import com.acrist.happytrip.exception.AppException;
import com.acrist.happytrip.exception.BadRequestException;
import com.acrist.happytrip.exception.ConflictException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.EventInvitationRepository;
import com.acrist.happytrip.repository.EventMemberRepository;
import com.acrist.happytrip.repository.EventRepository;
import com.acrist.happytrip.repository.UserRepository;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EventService {

    private static final Set<String> EDITABLE_FIELDS = Set.of(
            "title", "venue", "latitude", "longitude", "startsAt", "timeZone",
            "description", "url", "estimatedCost", "currency"
    );

    private final EventRepository eventRepository;
    private final EventMemberRepository eventMemberRepository;
    private final EventInvitationRepository eventInvitationRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    @Transactional
    public EventResponse create(String email, CreateEventRequest request) {
        Instant now = now();
        CreateEventRequest details = validateAndNormalize(request, now);
        User organizer = requireUser(email);
        Event event = eventRepository.save(new Event(
                organizer, details.title(), details.venue(), details.latitude(), details.longitude(),
                details.startsAt(), details.timeZone(),
                details.description(), details.url(), details.estimatedCost(), details.currency()
        ));
        EventMember membership = eventMemberRepository.save(new EventMember(event, organizer));
        return EventResponse.from(event, List.of(membership), now);
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID eventId, String email) {
        UUID userId = requireUser(email).getId();
        Event event = eventRepository.findById(eventId).orElseThrow(EventService::eventNotFound);
        requireAccess(event, userId);
        return response(event, now());
    }

    @Transactional(readOnly = true)
    public List<EventResponse.Summary> list(String email) {
        UUID userId = requireUser(email).getId();
        Instant now = now();
        return eventRepository.findAllAccessibleByUserId(userId).stream()
                .map(event -> EventResponse.Summary.from(event, now))
                .toList();
    }

    @Transactional
    public EventResponse update(UUID eventId, String email, ObjectNode patch) {
        Event event = lockForOrganizer(eventId, email);
        Instant now = now();
        requireUpcoming(event, now);
        CreateEventRequest details = validateAndNormalize(merge(event, patch), now);

        if (!event.getStartsAt().equals(details.startsAt())) {
            eventInvitationRepository.findActiveByEventId(eventId, now)
                    .ifPresent(invitation -> invitation.changeExpiry(details.startsAt()));
        }
        event.update(details.title(), details.venue(), details.latitude(), details.longitude(),
                details.startsAt(), details.timeZone(),
                details.description(), details.url(), details.estimatedCost(), details.currency());
        return response(event, now);
    }

    @Transactional
    public EventResponse cancel(UUID eventId, String email) {
        Event event = lockForOrganizer(eventId, email);
        Instant now = now();
        if (event.getCancelledAt() == null) {
            requireUpcoming(event, now);
            event.cancel(now);
        }
        return response(event, now);
    }

    @Transactional
    public EventResponse complete(UUID eventId, String email) {
        Event event = lockForOrganizer(eventId, email);
        Instant now = now();
        Event.Status status = event.statusAt(now);
        if (status == Event.Status.STARTED) {
            event.complete(now);
        } else if (status != Event.Status.COMPLETED) {
            throw new ConflictException("Завершить можно только начавшееся мероприятие");
        }
        return response(event, now);
    }

    void requireOrganizer(UUID eventId, String email) {
        UUID userId = requireUser(email).getId();
        Event event = eventRepository.findById(eventId).orElseThrow(EventService::eventNotFound);
        requireOrganizer(event, userId);
    }

    Event lockForOrganizer(UUID eventId, String email) {
        UUID userId = requireUser(email).getId();
        Event event = lock(eventId);
        requireOrganizer(event, userId);
        return event;
    }

    private void requireOrganizer(Event event, UUID userId) {
        if (!event.getOrganizer().getId().equals(userId)) {
            requireAccess(event, userId);
            throw new AppException("Действие доступно только организатору", HttpStatus.FORBIDDEN);
        }
    }

    Event lock(UUID eventId) {
        return eventRepository.findForUpdateById(eventId).orElseThrow(EventService::eventNotFound);
    }

    User requireUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));
    }

    Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    static void requireUpcoming(Event event, Instant now) {
        if (event.statusAt(now) != Event.Status.UPCOMING) {
            throw new ConflictException("Мероприятие уже началось или отменено");
        }
    }

    private void requireAccess(Event event, UUID userId) {
        if (!event.getOrganizer().getId().equals(userId)
                && !eventMemberRepository.existsByEvent_IdAndUser_Id(event.getId(), userId)) {
            throw eventNotFound();
        }
    }

    private EventResponse response(Event event, Instant now) {
        return EventResponse.from(event,
                eventMemberRepository.findAllByEvent_IdOrderByJoinedAtAscIdAsc(event.getId()), now);
    }

    private static NotFoundException eventNotFound() {
        return new NotFoundException("Мероприятие не найдено");
    }

    private CreateEventRequest merge(Event event, ObjectNode patch) {
        if (patch.isEmpty()) {
            throw new BadRequestException("Укажите поля изменения");
        }
        for (String field : patch.propertyNames()) {
            if (!EDITABLE_FIELDS.contains(field)) {
                throw new BadRequestException("Неизвестное поле мероприятия: " + field);
            }
        }

        CreateEventRequest updated;
        try {
            ObjectNode merged = jsonMapper.valueToTree(new CreateEventRequest(
                    event.getTitle(), event.getVenue(), event.getLatitude(), event.getLongitude(),
                    event.getStartsAt(), event.getTimeZone(),
                    event.getDescription(), event.getUrl(), event.getEstimatedCost(), event.getCurrency()
            ));
            merged.setAll(patch);
            updated = jsonMapper.treeToValue(merged, CreateEventRequest.class);
        } catch (JacksonException ex) {
            throw new BadRequestException("Некорректное поле мероприятия", ex);
        }
        var violations = validator.validate(updated);
        if (!violations.isEmpty()) {
            throw new BadRequestException(violations.iterator().next().getMessage());
        }
        return updated;
    }

    private static CreateEventRequest validateAndNormalize(CreateEventRequest request, Instant now) {
        Instant startsAt = request.startsAt().truncatedTo(ChronoUnit.MICROS);
        if (!startsAt.isAfter(now)) {
            throw new BadRequestException("Время начала должно быть в будущем");
        }

        ZoneId zone;
        try {
            zone = ZoneId.of(request.timeZone().strip());
        } catch (DateTimeException ex) {
            throw new BadRequestException("Некорректный часовой пояс", ex);
        }

        if ((request.estimatedCost() == null) != (request.currency() == null)) {
            throw new BadRequestException("Укажите сумму и валюту вместе");
        }

        Double latitude = request.latitude();
        Double longitude = request.longitude();
        if ((latitude == null) != (longitude == null)) {
            throw new BadRequestException("Укажите широту и долготу вместе");
        }
        if (latitude != null && !(latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180)) {
            throw new BadRequestException("Укажите допустимую широту и долготу");
        }

        String url = optionalText(request.url());
        if (url != null) {
            validateUrl(url);
        }

        return new CreateEventRequest(request.title().strip(), request.venue().strip(), latitude, longitude,
                startsAt, zone.getId(),
                optionalText(request.description()), url, request.estimatedCost(), request.currency());
    }

    private static void validateUrl(String url) {
        String message = "Укажите действительную ссылку HTTP или HTTPS";
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(message, ex);
        }
        if (uri.getHost() == null
                || (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))) {
            throw new BadRequestException(message);
        }
    }

    private static String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
