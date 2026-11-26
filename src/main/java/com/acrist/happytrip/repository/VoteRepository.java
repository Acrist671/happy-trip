package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.Vote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VoteRepository extends JpaRepository<Vote, UUID> {

    Optional<Vote> findByIdea_IdAndUser_Id(UUID ideaId, UUID userId);

    boolean existsByIdea_IdAndUser_Id(UUID ideaId, UUID userId);

    long countByIdea_Id(UUID ideaId);
}
