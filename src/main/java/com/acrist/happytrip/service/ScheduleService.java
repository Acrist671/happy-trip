package com.acrist.happytrip.service;

import com.acrist.happytrip.data.*;
import com.acrist.happytrip.dto.CreateScheduleItemRequest;
import com.acrist.happytrip.dto.ScheduleItemResponse;
import com.acrist.happytrip.dto.UpdateScheduleItemRequest;
import com.acrist.happytrip.exception.AppException;
import com.acrist.happytrip.exception.BadRequestException;
import com.acrist.happytrip.exception.ConflictException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.IdeaRepository;
import com.acrist.happytrip.repository.ScheduleItemRepository;
import com.acrist.happytrip.repository.TripMemberRepository;
import com.acrist.happytrip.repository.TripRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private final ScheduleItemRepository scheduleItemRepository;
    private final IdeaRepository ideaRepository;
    private final TripMemberRepository tripMemberRepository;
    private final TripRepository tripRepository;

    @Transactional(readOnly = true)
    public List<ScheduleItemResponse> list(UUID tripId, String email){
        requireMember(tripId, email);

        return scheduleItemRepository.findAllByTrip_IdOrderByStartsAtAsc(tripId)
                .stream()
                .map(ScheduleItemResponse::from)
                .toList();
    }

    @Transactional
    public ScheduleItemResponse create(
            UUID tripId,
            String email,
            CreateScheduleItemRequest request
    ){
        TripMember member = requireOrganizer(tripId, email);
        Trip trip = member.getTrip();

        Idea idea = ideaRepository.findByIdAndTrip_Id(request.ideaId(), tripId)
                .orElseThrow(() -> new NotFoundException("Идея не найдена"));

        if (scheduleItemRepository.existsByIdea_Id(idea.getId())) {
            throw new ConflictException("Идея уже находится в расписании");
        }

        validateTimes(trip, request.startsAt(), request.endsAt());

        ScheduleItem item = new ScheduleItem(trip, idea, request.startsAt(), request.endsAt());

        try {
            return ScheduleItemResponse.from(scheduleItemRepository.saveAndFlush(item));
        } catch (DataIntegrityViolationException exception){
            throw new ConflictException(
                    "Идея уже запланирована или пересекается с другой по времени",
                    exception
            );
        }
    }

    @Transactional
    public ScheduleItemResponse update(
            UUID tripId,
            UUID itemId,
            String email,
            UpdateScheduleItemRequest request
    ) {
        TripMember member = requireOrganizer(tripId, email);

        ScheduleItem item = scheduleItemRepository.findByIdAndTrip_Id(itemId, tripId)
                .orElseThrow(() -> new NotFoundException("Пункт расписания не найден"));

        validateTimes(member.getTrip(), request.startsAt(), request.endsAt());
        item.reschedule(request.startsAt(), request.endsAt());

        try {
            return ScheduleItemResponse.from(scheduleItemRepository.saveAndFlush(item));
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "Время пересекается с другим занятием",
                    exception
            );
        }
    }

    @Transactional
    public void delete(UUID tripId, UUID itemId, String email) {
        requireOrganizer(tripId, email);

        ScheduleItem item = scheduleItemRepository.findByIdAndTrip_Id(itemId, tripId)
                .orElseThrow(() -> new NotFoundException("Пункт расписания не найден"));

        scheduleItemRepository.delete(item);
    }

    private TripMember requireMember(UUID tripId, String email) {
        return tripMemberRepository.findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
    }

    private TripMember requireOrganizer(UUID tripId, String email) {
        tripRepository.findByIdForUpdate(tripId)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
        TripMember member = requireMember(tripId, email);

        if (member.getRole() != TripRole.ORGANIZER) {
            throw new AppException(
                    "Управлять расписанием может только организатор",
                    HttpStatus.FORBIDDEN
            );
        }

        return member;
    }

    private void validateTimes(Trip trip, Instant startsAt, Instant endsAt) {
        if (!endsAt.isAfter(startsAt)) {
            throw new BadRequestException("Время окончания должно быть позже времени начала");
        }

        ZoneId zoneId = ZoneId.of(trip.getTimeZone());
        Instant tripStart = trip.getStartDate()
                .atStartOfDay(zoneId)
                .toInstant();
        Instant tripEnd = trip.getEndDate()
                .plusDays(1)
                .atStartOfDay(zoneId)
                .toInstant();

        if (startsAt.isBefore(tripStart) || endsAt.isAfter(tripEnd)) {
            throw new BadRequestException("Время занятия должно попадать в даты поездки");
        }
    }
}
