package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.EventMember;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventMemberRepository extends JpaRepository<EventMember, UUID> {

    boolean existsByEvent_IdAndUser_Id(UUID eventId, UUID userId);

    @EntityGraph(attributePaths = "user")
    List<EventMember> findAllByEvent_IdOrderByJoinedAtAscIdAsc(UUID eventId);
}
