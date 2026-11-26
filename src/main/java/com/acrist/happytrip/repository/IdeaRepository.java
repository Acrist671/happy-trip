package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.Idea;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IdeaRepository extends JpaRepository<Idea, UUID> {

    @EntityGraph(attributePaths = "author")
    Optional<Idea> findByIdAndTrip_Id(UUID id, UUID tripId);

    @EntityGraph(attributePaths = "author")
    List<Idea> findAllByTrip_Id(UUID tripId);
}
