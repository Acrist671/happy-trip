package com.acrist.happytrip.repository;

import com.acrist.happytrip.data.Event;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID> {

    @Query("""
            select e from Event e
            where e.organizer.id = :userId
               or exists (
                   select m.id from EventMember m
                   where m.event = e and m.user.id = :userId
               )
            order by e.startsAt asc, e.id asc
            """)
    List<Event> findAllAccessibleByUserId(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Event> findForUpdateById(UUID eventId);
}
