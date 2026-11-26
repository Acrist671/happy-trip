package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.TripInvitation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TripInvitationRepository extends JpaRepository<TripInvitation, UUID> {

    @EntityGraph(attributePaths = "trip")
    Optional<TripInvitation> findByTokenHash(String tokenHash);

    @Query("select i.trip.id from TripInvitation i where i.tokenHash = :tokenHash")
    Optional<UUID> findTripIdByTokenHash(@Param("tokenHash") String tokenHash);
}
