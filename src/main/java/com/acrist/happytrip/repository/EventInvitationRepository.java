package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.EventInvitation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface EventInvitationRepository extends JpaRepository<EventInvitation, UUID> {

    @EntityGraph(attributePaths = "event")
    Optional<EventInvitation> findByTokenHash(String tokenHash);

    @Query("select i.event.id from EventInvitation i where i.tokenHash = :tokenHash")
    Optional<UUID> findEventIdByTokenHash(@Param("tokenHash") String tokenHash);

    @Query("""
            select i from EventInvitation i
            where i.event.id = :eventId
              and i.revokedAt is null
              and i.createdAt <= :now
              and i.expiresAt > :now
            """)
    Optional<EventInvitation> findActiveByEventId(
            @Param("eventId") UUID eventId,
            @Param("now") Instant now
    );
}
