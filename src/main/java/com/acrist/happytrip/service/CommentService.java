package com.acrist.happytrip.service;

import com.acrist.happytrip.data.Comment;
import com.acrist.happytrip.data.Idea;
import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.dto.CommentResponse;
import com.acrist.happytrip.exception.AppException;
import com.acrist.happytrip.exception.NotFoundException;
import com.acrist.happytrip.repository.CommentRepository;
import com.acrist.happytrip.repository.IdeaRepository;
import com.acrist.happytrip.repository.TripMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final IdeaRepository ideaRepository;
    private final TripMemberRepository tripMemberRepository;

    @Transactional
    public CommentResponse create(UUID tripId, UUID ideaId, String email, String text){
        TripMember member = requireMember(tripId, email);
        Idea idea = requireIdea(ideaId, tripId);

        Comment comment = commentRepository.saveAndFlush(
                new Comment(idea, member.getUser(), text.trim())
        );
        return CommentResponse.from(comment);
    }

    @Transactional
    public void delete(UUID tripId, UUID ideaId, UUID commentId, String email){
        TripMember member = requireMember(tripId, email);
        requireIdea(ideaId, tripId);

        Comment comment = commentRepository.findByIdAndIdea_Id(commentId, ideaId)
                .orElseThrow(() -> new NotFoundException("Комментарий не найден"));

        if (!comment.getAuthor().getId().equals(member.getUser().getId())) {
            throw new AppException(
                    "Комментарий может удалить только его автор",
                    HttpStatus.FORBIDDEN
            );
        }

        commentRepository.delete(comment);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(UUID tripId, UUID ideaId, String email){
        requireMember(tripId, email);
        requireIdea(ideaId, tripId);

        return commentRepository.findAllByIdea_IdOrderByCreatedAtAscIdAsc(ideaId)
                .stream()
                .map(CommentResponse::from)
                .toList();
    }

    private TripMember requireMember(UUID tripId, String email){
        return tripMemberRepository.findByTrip_IdAndUser_EmailIgnoreCase(tripId, email)
                .orElseThrow(() -> new NotFoundException("Поездка не найдена"));
    }

    private Idea requireIdea(UUID ideaId, UUID tripId){
        return ideaRepository.findByIdAndTrip_Id(ideaId, tripId)
                .orElseThrow(() -> new NotFoundException("Идея не найдена"));
    }
}
