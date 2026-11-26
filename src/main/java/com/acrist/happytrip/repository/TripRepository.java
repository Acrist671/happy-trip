package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.Trip;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TripRepository extends JpaRepository<Trip, UUID>{

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trip t where t.id = :tripId")
    Optional<Trip> findByIdForUpdate(@Param("tripId") UUID uuid);

    // PostgreSQL cascades the delete. Clear the persistence context of the removed entities.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Trip t where t.id = :tripId")
    void deleteTripById(@Param("tripId") UUID tripId);
}
