package com.acrist.happytrip.api.member;

import com.acrist.happytrip.api.support.ApiTestSupport;
import com.acrist.happytrip.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TripMemberApiTests extends ApiTestSupport {

    private static final String TRIP_URL = "/api/v1/trips/{tripId}";
    private static final String MY_TRIPS_URL = "/api/v1/users/me/trips";

    @Test
    void organizerCanLeaveAfterTransferringRole() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        TestUser participant = createParticipant(organizer, tripId);

        UUID participantId = getUserId(participant);

        mvc.perform(delete(TRIP_URL + "/members/me", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRANSFER_REQUIRED"));

        mvc.perform(post(TRIP_URL + "/organizer/transfer", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsBytes(Map.of("userId", participantId))))
                .andExpect(status().isNoContent());

        assertTripRole(organizer, tripId, "PARTICIPANT");
        assertTripRole(participant, tripId, "ORGANIZER");

        mvc.perform(delete(TRIP_URL + "/members/me", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get(MY_TRIPS_URL).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(get(TRIP_URL, tripId).session(organizer.session()))
                .andExpect(status().isNotFound());

        mvc.perform(get(TRIP_URL + "/members", tripId).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userId").value(participantId.toString()))
                .andExpect(jsonPath("$[0].role").value("ORGANIZER"));
    }

    @Test
    void participantCannotTransferOrganizerRole() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        TestUser participant = createParticipant(organizer, tripId);
        TestUser candidate = createParticipant(organizer, tripId);
        UUID candidateId = getUserId(candidate);

        mvc.perform(post(TRIP_URL + "/organizer/transfer", tripId)
                        .session(participant.session())
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content(jsonMapper.writeValueAsBytes(Map.of("userId", candidateId))))
                .andExpect(status().isForbidden());

        assertTripRole(organizer, tripId, "ORGANIZER");
        assertTripRole(candidate, tripId, "PARTICIPANT");
    }

    @Test
    void userOutsideTripCannotListMembers() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        TestUser outsider = createUser();

        mvc.perform(get(TRIP_URL + "/members", tripId).session(outsider.session()))
                .andExpect(status().isNotFound());
    }

    private UUID getUserId(TestUser user) throws Exception {
        MvcResult profile = mvc.perform(get("/api/v1/users/me").session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(user.email()))
                .andReturn();

        return jsonMapper.readValue(
                profile.getResponse().getContentAsByteArray(),
                UserResponse.class
        ).id();
    }

    private void assertTripRole(TestUser user, UUID tripId, String role) throws Exception {
        mvc.perform(get(MY_TRIPS_URL).session(user.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].trip.id").value(tripId.toString()))
                .andExpect(jsonPath("$[0].role").value(role));
    }
}
