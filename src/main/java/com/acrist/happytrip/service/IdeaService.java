package com.acrist.happytrip.service;

import com.acrist.happytrip.data.Idea;
import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.dto.CreateIdeaRequest;
import com.acrist.happytrip.dto.IdeaResponse;
import com.acrist.happytrip.exception.AppException;
import com.acrist.happytrip.exception.BadRequestException;
import com.acrist.happytrip.exception.ConflictException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.IdeaRepository;
import com.acrist.happytrip.repository.ScheduleItemRepository;
import com.acrist.happytrip.repository.TripMemberRepository;
import com.acrist.happytrip.repository.VoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.Validator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class IdeaService {

    private static final Set<String> EDITABLE_FIELDS =
            Set.of("title", "description", "estimatedCost", "currency", "url");

    private final JsonMapper jsonMapper;
    private final Validator validator;

    private final IdeaRepository ideaRepository;
    private final TripMemberRepository tripMemberRepository;
    private final VoteRepository voteRepository;
    private final ScheduleItemRepository scheduleItemRepository;

    @Transactional
    public UUID create(UUID tripId, String email, CreateIdeaRequest request){
        if ((request.estimatedCost() == null) != (request.currency() == null)){
            throw new BadRequestException("Стоимость и валюту нужно указать вместе");
        }

        TripMember tripMember = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        Idea idea = new Idea(
                tripMember.getTrip(),
                tripMember.getUser(),
                request.title().trim(),
                request.description().trim(),
                request.estimatedCost(),
                request.currency(),
                request.url()
        );

        return ideaRepository.save(idea).getId();
    }

    @Transactional(readOnly = true)
    public IdeaResponse get(UUID tripId, UUID ideaId, String email){
        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        Idea idea = ideaRepository.findByIdAndTrip_Id(ideaId, tripId)
                .orElseThrow(() -> new NotFoundException("Идея не найдена"));

        return toResponse(
                idea,
                member.getUser().getId(),
                scheduleItemRepository.existsByIdea_Id(ideaId)
        );
    }

    @Transactional
    public IdeaResponse update(UUID tripId, UUID ideaId, String email, ObjectNode patch){
        if (patch == null || patch.isEmpty()){
            throw new BadRequestException("Укажите поля изменения");
        }

        for (String field : patch.propertyNames()){
            if (!EDITABLE_FIELDS.contains(field)){
                throw new BadRequestException("Неизвестное поле идеи: " + field);
            }
        }

        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        Idea idea = ideaRepository.findByIdAndTrip_Id(ideaId, tripId)
                .orElseThrow(() -> new NotFoundException("Идея не найдена"));

        if (!idea.getAuthor().getId().equals(member.getUser().getId())) {
            throw new AppException(
                    "Изменить идею может только её автор",
                    HttpStatus.FORBIDDEN
            );
        }

        if (scheduleItemRepository.existsByIdea_Id(ideaId)) {
            throw new ConflictException(
                    "Нельзя изменить идею, пока она находится в расписании"
            );
        }

        CreateIdeaRequest updated;
        try{
            ObjectNode merged = jsonMapper.valueToTree(new CreateIdeaRequest(
                    idea.getTitle(),
                    idea.getDescription(),
                    idea.getEstimatedCost(),
                    idea.getCurrency(),
                    idea.getUrl()
            ));
            merged.setAll(patch);
            updated = jsonMapper.treeToValue(merged, CreateIdeaRequest.class);
        }
        catch (JacksonException e){
            throw new BadRequestException("Некорректное поле идеи", e);
        }

        var violations = validator.validate(updated);
        if (!violations.isEmpty()){
            throw new BadRequestException(violations.iterator().next().getMessage());
        }
        if ((updated.estimatedCost() == null) != (updated.currency() == null)){
            throw new BadRequestException("Цена и валюта должны быть объявлены вместе");
        }

        idea.updateDetails(
                updated.title().trim(),
                updated.description().trim(),
                updated.estimatedCost(),
                updated.currency(),
                updated.url()
        );

        return toResponse(idea, member.getUser().getId(), false);
    }

    @Transactional
    public void delete(UUID tripId, UUID ideaId, String email){
        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        Idea idea = ideaRepository.findByIdAndTrip_Id(ideaId, tripId)
                .orElseThrow(() -> new NotFoundException("Идея не найдена"));

        if (!idea.getAuthor().getId().equals(member.getUser().getId())) {
            throw new AppException(
                    "Удалить идею может только ее автор",
                    HttpStatus.FORBIDDEN
            );
        }

        if (scheduleItemRepository.existsByIdea_Id(ideaId)) {
            throw new ConflictException(
                    "Нельзя удалить идею, пока она находится в расписании"
            );
        }

        ideaRepository.delete(idea);
    }

    @Transactional(readOnly = true)
    public List<IdeaResponse> list(UUID tripId, String email){
        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        UUID userId = member.getUser().getId();

        Set<UUID> scheduledIdeaIds = scheduleItemRepository
                .findAllByTrip_IdOrderByStartsAtAsc(tripId)
                .stream()
                .map(item -> item.getIdea().getId())
                .collect(Collectors.toSet());

        return ideaRepository.findAllByTrip_Id(tripId)
                .stream()
                .map(idea -> toResponse(idea, userId, scheduledIdeaIds.contains(idea.getId())))
                .sorted(Comparator
                        .comparingLong(IdeaResponse::voteCount).reversed()
                        .thenComparing(IdeaResponse::createdAt, Comparator.reverseOrder()))
                .toList();
    }

    private IdeaResponse toResponse(Idea idea, UUID userId, boolean scheduled){
        return IdeaResponse.from(
                idea,
                voteRepository.countByIdea_Id(idea.getId()),
                voteRepository.existsByIdea_IdAndUser_Id(idea.getId(), userId),
                scheduled
        );
    }
}
