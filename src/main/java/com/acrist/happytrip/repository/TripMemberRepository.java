package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.TripMember;
import com.acrist.happytrip.data.TripRole;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripMemberRepository extends JpaRepository<TripMember, UUID> {

    Optional<TripMember> findByTrip_IdAndUser_Id(UUID tripId, UUID userId);

    boolean existsByTrip_IdAndUser_Id(UUID tripId, UUID userId);

    Optional<TripMember> findByTrip_IdAndRole(UUID tripId, TripRole role);

    long countByTrip_Id(UUID tripId);

    @EntityGraph(attributePaths = "trip")
    Optional<TripMember> findByTrip_IdAndUser_EmailIgnoreCase(UUID tripId, String email);

    @EntityGraph(attributePaths = "trip")
    List<TripMember> findAllByUser_EmailIgnoreCase(String email);

    @EntityGraph(attributePaths = "trip")
    List<TripMember> findAllByUser_Id(UUID userId);

    @EntityGraph(attributePaths = "user")
    List<TripMember> findAllByTrip_Id(UUID tripId);
}
