package com.acrist.happytrip.service;

import com.acrist.happytrip.data.Idea;
import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.data.User;
import com.acrist.happytrip.data.Vote;
import com.acrist.happytrip.exception.ConflictException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.IdeaRepository;
import com.acrist.happytrip.repository.ScheduleItemRepository;
import com.acrist.happytrip.repository.TripMemberRepository;
import com.acrist.happytrip.repository.VoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VoteService {

    private final VoteRepository voteRepository;
    private final TripMemberRepository tripMemberRepository;
    private final IdeaRepository ideaRepository;
    private final ScheduleItemRepository scheduleItemRepository;

    @Transactional
    public void add(UUID tripId, UUID ideaId, String email){
        VoteTarget voteTarget = resolve(tripId, ideaId, email);

        if (!voteRepository.existsByIdea_IdAndUser_Id(ideaId, voteTarget.user.getId())){
            voteRepository.save(new Vote(voteTarget.idea, voteTarget.user));
        }
    }

    @Transactional
    public void remove(UUID tripId, UUID ideaId, String email){
        VoteTarget voteTarget = resolve(tripId, ideaId, email);

        voteRepository.findByIdea_IdAndUser_Id(ideaId, voteTarget.user.getId())
                .ifPresent(voteRepository::delete);
    }

    private VoteTarget resolve(UUID tripId, UUID ideaId, String email) {
        TripMember member = tripMemberRepository
                .findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));

        Idea idea = ideaRepository.findByIdAndTrip_Id(ideaId, tripId)
                .orElseThrow(() -> new NotFoundException("Идея не найдена"));

        if (scheduleItemRepository.existsByIdea_Id(ideaId)) {
            throw new ConflictException(
                    "Нельзя менять голосование, пока идея находится в расписании"
            );
        }

        return new VoteTarget(idea, member.getUser());
    }

    private record VoteTarget(Idea idea, User user) {}
}
