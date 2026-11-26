package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.Comment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CommentRepository extends JpaRepository<Comment, UUID> {

    @EntityGraph(attributePaths = "author")
    List<Comment> findAllByIdea_IdOrderByCreatedAtAscIdAsc(UUID ideaId);

    @EntityGraph(attributePaths = "author")
    Optional<Comment> findByIdAndIdea_Id(UUID commentId, UUID ideaId);
}
