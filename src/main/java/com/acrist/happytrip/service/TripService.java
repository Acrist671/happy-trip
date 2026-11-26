package com.acrist.happytrip.service;

import com.acrist.happytrip.data.Trip;
import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.data.TripRole;
import com.acrist.happytrip.data.User;
import com.acrist.happytrip.dto.CreateTripRequest;
import com.acrist.happytrip.dto.TripMemberResponse;
import com.acrist.happytrip.exception.AppException;
import com.acrist.happytrip.exception.BadRequestException;
import com.acrist.happytrip.exception.ConflictException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.exception.TripLeaveConflictException;
import com.acrist.happytrip.repository.ScheduleItemRepository;
import com.acrist.happytrip.repository.TripMemberRepository;
import com.acrist.happytrip.repository.TripRepository;
import com.acrist.happytrip.repository.UserRepository;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TripService {

    private final UserRepository userRepository;
    private final TripRepository tripRepository;
    private final TripMemberRepository tripMemberRepository;
    private final ScheduleItemRepository scheduleItemRepository;

    private final JsonMapper jsonMapper;
    private final Validator validator;
    private final Clock clock;

    private static final Set<String> EDITABLE_FIELDS =
            Set.of("title", "city", "timeZone", "startDate", "endDate");


    @Transactional
    public Trip createTrip(String organizerEmail, String title, String city,
                           String timeZone, LocalDate startDate, LocalDate endDate) {
        ZoneId zone = validateDates(startDate, endDate, timeZone);
        validateStartDate(startDate, LocalDate.now(clock.withZone(zone)));

        User organizer = userRepository.findByEmailIgnoreCase(organizerEmail)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден"));

        Trip trip = tripRepository
                .save(new Trip(title, city, timeZone, startDate, endDate));

        tripMemberRepository
                .save(new TripMember(trip, organizer, TripRole.ORGANIZER));

        return trip;
    }

    @Transactional(readOnly = true)
    public Optional<Trip> findTripForUser(UUID tripId, String email){
        return tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .map(TripMember::getTrip);
    }

    @Transactional(readOnly = true)
    public List<TripMember> findMyTrips(String email){
        return tripMemberRepository.findAllByUser_EmailIgnoreCase(email);
    }

    @Transactional(readOnly = true)
    public List<TripMemberResponse> listMembers(UUID tripId, String email){
        requireMember(tripId, email);

        return tripMemberRepository.findAllByTrip_Id(tripId)
                .stream()
                .map(TripMemberResponse::from)
                .toList();
    }

    @Transactional
    public void transferOrganizer(UUID tripId, String email, UUID targetUserId) {
        lockTrip(tripId);
        TripMember current = requireOrganizer(tripId, email);

        if (current.getUser().getId().equals(targetUserId)) {
            throw new BadRequestException("Выберите другого участника поездки");
        }

        TripMember target = tripMemberRepository.findByTrip_IdAndUser_Id(tripId, targetUserId)
                .orElseThrow(() -> new NotFoundException("Участник поездки не найден"));

        current.changeRole(TripRole.PARTICIPANT);
        tripMemberRepository.flush();
        target.changeRole(TripRole.ORGANIZER);
    }

    @Transactional
    public void leaveTrip(UUID tripId, String email) {
        lockTrip(tripId);
        TripMember member = requireMember(tripId, email);

        if (member.getRole() == TripRole.ORGANIZER) {
            if (tripMemberRepository.countByTrip_Id(tripId) > 1) {
                throw new TripLeaveConflictException(
                        "Перед выходом передайте роль организатора другому участнику",
                        TripLeaveConflictException.Code.TRANSFER_REQUIRED
                );
            }

            throw new TripLeaveConflictException(
                    "Вы единственный участник. Чтобы убрать поездку, удалите её.",
                    TripLeaveConflictException.Code.DELETE_TRIP_REQUIRED
            );
        }

        tripMemberRepository.delete(member);
    }

    @Transactional
    public void deleteTrip(UUID tripId, String email) {
        lockTrip(tripId);
        requireOrganizer(tripId, email);

        if (tripMemberRepository.countByTrip_Id(tripId) > 1) {
            throw new ConflictException(
                    "Удалить поездку можно, когда в ней остался только организатор"
            );
        }

        tripRepository.deleteTripById(tripId);
    }

    @Transactional
    public Trip updateTrip(UUID tripId, String email, ObjectNode patch) {
        Trip trip = lockTrip(tripId);
        requireOrganizer(tripId, email);

        CreateTripRequest updated = mergeTripDetails(trip, patch);
        ZoneId zone = validateDates(updated.startDate(), updated.endDate(), updated.timeZone());
        LocalDate today = LocalDate.now(clock.withZone(zone));
        if (!updated.startDate().equals(trip.getStartDate())) {
            validateStartDate(updated.startDate(), today);
        }
        if (!updated.endDate().equals(trip.getEndDate()) && updated.endDate().isBefore(today)) {
            throw new BadRequestException("Дата окончания поездки не может быть раньше сегодняшнего дня.");
        }
        validateScheduleBounds(tripId, updated.startDate(), updated.endDate(), zone);

        trip.updateDetails(
                updated.title(),
                updated.city(),
                updated.timeZone(),
                updated.startDate(),
                updated.endDate()
        );

        return trip;
    }

    private TripMember requireOrganizer(UUID tripId, String email) {
        TripMember member = requireMember(tripId, email);

        if (member.getRole() != TripRole.ORGANIZER) {
            throw new AppException("Действие доступно только организатору", HttpStatus.FORBIDDEN);
        }

        return member;
    }

    private CreateTripRequest mergeTripDetails(Trip trip, ObjectNode patch) {
        if (patch == null || patch.isEmpty()) {
            throw new BadRequestException("Укажите поля изменения");
        }

        for (String field : patch.propertyNames()) {
            if (!EDITABLE_FIELDS.contains(field)) {
                throw new BadRequestException("Неизвестное поле поездки: " + field);
            }
        }

        CreateTripRequest updated;
        try {
            ObjectNode merged = jsonMapper.valueToTree(new CreateTripRequest(
                    trip.getTitle(),
                    trip.getCity(),
                    trip.getTimeZone(),
                    trip.getStartDate(),
                    trip.getEndDate()
            ));
            merged.setAll(patch);
            updated = jsonMapper.treeToValue(merged, CreateTripRequest.class);
        } catch (JacksonException ex) {
            throw new BadRequestException("Некорректное поле поездки", ex);
        }

        var violations = validator.validate(updated);
        if (!violations.isEmpty()) {
            throw new BadRequestException(violations.iterator().next().getMessage());
        }

        return updated;
    }

    private ZoneId validateDates(LocalDate startDate, LocalDate endDate, String timeZone) {
        if (startDate.isAfter(endDate)) {
            throw new BadRequestException("Некорректные даты поездки");
        }

        try {
            return ZoneId.of(timeZone);
        } catch (DateTimeException ex) {
            throw new BadRequestException("Некорректный часовой пояс", ex);
        }
    }

    private static void validateStartDate(LocalDate startDate, LocalDate today) {
        if (startDate.isBefore(today)) {
            throw new BadRequestException("Дата начала поездки не может быть раньше сегодняшнего дня.");
        }
    }

    private void validateScheduleBounds(
            UUID tripId, LocalDate startDate, LocalDate endDate, ZoneId zone
    ) {
        Instant start = startDate.atStartOfDay(zone).toInstant();
        Instant endExclusive = endDate.plusDays(1).atStartOfDay(zone).toInstant();

        if (scheduleItemRepository.existsByTrip_IdAndStartsAtBefore(tripId, start)
                || scheduleItemRepository.existsByTrip_IdAndEndsAtAfter(tripId, endExclusive)) {
            throw new ConflictException("Существующее расписание выходит за новые границы поездки");
        }
    }

    private TripMember requireMember(UUID tripId, String email) {
        return tripMemberRepository.findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
    }

    private Trip lockTrip(UUID tripId) {
        return tripRepository.findByIdForUpdate(tripId)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
    }
}
