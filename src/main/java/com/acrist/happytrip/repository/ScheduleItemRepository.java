package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.ScheduleItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduleItemRepository extends JpaRepository<ScheduleItem, UUID> {

    @EntityGraph(attributePaths = {"idea", "idea.author"})
    List<ScheduleItem> findAllByTrip_IdOrderByStartsAtAsc(UUID tripId);

    Optional<ScheduleItem> findByIdAndTrip_Id(UUID id, UUID tripId);

    boolean existsByIdea_Id(UUID ideaId);

    boolean existsByTrip_IdAndStartsAtBefore(UUID tripId, Instant startsAt);

    boolean existsByTrip_IdAndEndsAtAfter(UUID tripId, Instant endsAt);
}
