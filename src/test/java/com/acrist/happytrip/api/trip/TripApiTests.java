package com.acrist.happytrip.api.trip;

import com.acrist.happytrip.api.support.ApiTestSupport;
import com.acrist.happytrip.data.Trip;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TripApiTests.FixedClockConfig.class)
@Transactional
public class TripApiTests extends ApiTestSupport {

    private static final String TRIP_URL = "/api/v1/trips/{tripId}";

    @Autowired
    private EntityManager entityManager;

    @Test
    void cannotCreateTripStartingBeforeTodayInItsTimeZone() throws Exception {
        TestUser organizer = createUser();

        createLosAngelesTripStartingOn(organizer, "2026-11-29")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Дата начала поездки не может быть раньше сегодняшнего дня."));
    }

    @Test
    void canCreateTripStartingTodayInItsTimeZoneEvenWhenUtcIsAlreadyTomorrow() throws Exception {
        TestUser organizer = createUser();

        createLosAngelesTripStartingOn(organizer, "2026-11-30")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.startDate").value("2026-11-30"));
    }

    @Test
    void organizerCanOpenOwnTrip() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);

        mvc.perform(get("/api/v1/trips/{tripId}", tripId)
                        .session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(tripId.toString()))
                .andExpect(jsonPath("$.title").value("Test Trip"))
                .andExpect(jsonPath("$.timeZone").value("Europe/Moscow"));
    }

    @Test
    void userCannotOpenTripTheyDidNotJoin() throws Exception {
        TestUser organizer = createUser();
        TestUser otherUser = createUser();
        UUID tripId = createTrip(organizer);

        mvc.perform(get("/api/v1/trips/{tripId}", tripId)
                        .session(otherUser.session()))
                .andExpect(status().isNotFound());
    }

    @Test
    void myTripsContainsOnlyTripsOfCurrentUser() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        createTrip(createUser());

        mvc.perform(get("/api/v1/users/me/trips")
                        .session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].trip.id").value(tripId.toString()))
                .andExpect(jsonPath("$[0].role").value("ORGANIZER"));
    }

    @Test
    void organizerCannotDeleteTripWithOtherMembers() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        TestUser participant = createParticipant(organizer, tripId);

        mvc.perform(delete(TRIP_URL, tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict());

        mvc.perform(get(TRIP_URL, tripId).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(tripId.toString()));
    }

    @Test
    void soleOrganizerMustDeleteTripInsteadOfLeaving() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        var invitation = createInvitation(organizer, tripId);

        mvc.perform(delete(TRIP_URL + "/members/me", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DELETE_TRIP_REQUIRED"));

        mvc.perform(delete(TRIP_URL, tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/users/me/trips").session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(get(TRIP_URL, tripId).session(organizer.session()))
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/invitations/{token}", invitation.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void organizerCanChangeTitleWithoutChangingOtherFields() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);

        patchTrip(organizer, tripId, """
                {"title": "Updated trip"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated trip"));

        mvc.perform(get(TRIP_URL, tripId).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated trip"))
                .andExpect(jsonPath("$.city").value("Moscow"))
                .andExpect(jsonPath("$.timeZone").value("Europe/Moscow"))
                .andExpect(jsonPath("$.startDate").value("2030-05-01"))
                .andExpect(jsonPath("$.endDate").value("2030-05-05"));
    }

    @Test
    void changedStartDateMustBeTodayOrLaterInUpdatedTimeZone() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);

        patchTrip(organizer, tripId, """
                {"startDate": "2026-11-30"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Дата начала поездки не может быть раньше сегодняшнего дня."));

        patchTrip(organizer, tripId, """
                {"startDate": "2026-11-30", "timeZone": "America/Los_Angeles"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value("2026-11-30"))
                .andExpect(jsonPath("$.timeZone").value("America/Los_Angeles"));
    }

    @Test
    void historicalTripDatesCanBeKeptButNotChangedToAnotherPastDate() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        Trip trip = entityManager.find(Trip.class, tripId);
        trip.updateDetails(trip.getTitle(), trip.getCity(), trip.getTimeZone(),
                LocalDate.parse("2026-11-28"), LocalDate.parse("2026-11-30"));
        entityManager.flush();

        patchTrip(organizer, tripId, """
                {"endDate": "2026-11-29"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Дата окончания поездки не может быть раньше сегодняшнего дня."));

        patchTrip(organizer, tripId, """
                {"title": "Renamed trip", "startDate": "2026-11-28", "endDate": "2026-11-30"}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed trip"))
                .andExpect(jsonPath("$.startDate").value("2026-11-28"))
                .andExpect(jsonPath("$.endDate").value("2026-11-30"));
    }

    @Test
    void organizerCannotShortenTripPastScheduledActivity() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);

        mvc.perform(post(TRIP_URL + "/schedule", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "ideaId": "%s",
                                  "startsAt": "2030-05-05T09:00:00+03:00",
                                  "endsAt": "2030-05-05T11:00:00+03:00"
                                }
                                """.formatted(ideaId)))
                .andExpect(status().isCreated());

        patchTrip(organizer, tripId, """
                {"endDate": "2030-05-04"}
                """)
                .andExpect(status().isConflict());

        mvc.perform(get(TRIP_URL, tripId).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endDate").value("2030-05-05"));
    }

    @Test
    void participantCannotEditOrDeleteTrip() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        TestUser participant = createParticipant(organizer, tripId);

        patchTrip(participant, tripId, """
                {"title": "Updated by participant"}
                """)
                .andExpect(status().isForbidden());

        mvc.perform(delete(TRIP_URL, tripId)
                        .session(participant.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isForbidden());

        mvc.perform(get(TRIP_URL, tripId).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Trip"));
    }

    private ResultActions createLosAngelesTripStartingOn(TestUser user, String startDate)
            throws Exception {
        return mvc.perform(post("/api/v1/trips")
                .session(user.session())
                .with(csrf().asHeader())
                .contentType(APPLICATION_JSON)
                .content("""
                        {
                          "title": "Los Angeles trip",
                          "city": "Los Angeles",
                          "timeZone": "America/Los_Angeles",
                          "startDate": "%s",
                          "endDate": "2026-12-02"
                        }
                        """.formatted(startDate)));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClockConfig {

        @Bean
        @Primary
        Clock testClock() {
            return Clock.fixed(Instant.parse("2026-12-01T01:00:00Z"), ZoneOffset.UTC);
        }
    }

    private ResultActions patchTrip(TestUser user, UUID tripId, String body) throws Exception {
        return mvc.perform(patch(TRIP_URL, tripId)
                .session(user.session())
                .with(csrf().asHeader())
                .contentType(APPLICATION_JSON)
                .content(body));
    }
}
