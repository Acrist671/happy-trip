package com.acrist.happytrip.api.schedule;

import com.acrist.happytrip.api.support.ApiTestSupport;
import com.acrist.happytrip.dto.ScheduleItemResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ScheduleApiTests extends ApiTestSupport {

    @Test
    void organizerCanAddAndViewScheduleItem() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);

        mvc.perform(post("/api/v1/trips/{tripId}/schedule", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                ideaId,
                                "2030-05-01T09:00:00+03:00",
                                "2030-05-01T11:00:00+03:00"
                        )))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ideaId").value(ideaId.toString()))
                .andExpect(jsonPath("$.ideaTitle").value("Test Idea"));

        mvc.perform(get("/api/v1/trips/{tripId}/schedule", tripId)
                        .session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ideaId").value(ideaId.toString()));
    }

    @Test
    void overlappingScheduleItemsAreRejected() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID firstIdeaId = createIdea(organizer, tripId);
        UUID secondIdeaId = createIdea(organizer, tripId);

        mvc.perform(post("/api/v1/trips/{tripId}/schedule", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                firstIdeaId,
                                "2030-05-01T09:00:00+03:00",
                                "2030-05-01T11:00:00+03:00"
                        )))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/v1/trips/{tripId}/schedule", tripId)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                secondIdeaId,
                                "2030-05-01T10:00:00+03:00",
                                "2030-05-01T12:00:00+03:00"
                        )))
                .andExpect(status().isConflict());
    }

    @Test
    void votingIsLockedWhileIdeaIsScheduledAndReopensAfterRemoval() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);

        TestUser participant = createParticipant(organizer, tripId);
        String ideaUrl = "/api/v1/trips/" + tripId + "/ideas/" + ideaId;
        String voteUrl = ideaUrl + "/votes/me";
        String scheduleUrl = "/api/v1/trips/" + tripId + "/schedule";

        mvc.perform(post(voteUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        MvcResult scheduleResult = mvc.perform(post(scheduleUrl)
                .session(organizer.session())
                .with(csrf().asHeader())
                .contentType(MediaType.APPLICATION_JSON)
                .content(scheduleJson(
                        ideaId,
                        "2030-05-01T09:00:00+03:00",
                        "2030-05-01T11:00:00+03:00"
                )))
                .andExpect(status().isCreated())
                .andReturn();

        ScheduleItemResponse item = jsonMapper.readValue(
                scheduleResult.getResponse().getContentAsString(),
                ScheduleItemResponse.class
        );

        mvc.perform(post(voteUrl)
                        .session(participant.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict());

        mvc.perform(delete(voteUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isConflict());

        mvc.perform(get(ideaUrl).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduled").value(true))
                .andExpect(jsonPath("$.votedByMe").value(true))
                .andExpect(jsonPath("$.voteCount").value(1));

        mvc.perform(delete(scheduleUrl + "/" + item.id())
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get(ideaUrl).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scheduled").value(false))
                .andExpect(jsonPath("$.votedByMe").value(true))
                .andExpect(jsonPath("$.voteCount").value(1));

        mvc.perform(delete(voteUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(post(voteUrl)
                        .session(participant.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get(ideaUrl).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.votedByMe").value(false))
                .andExpect(jsonPath("$.voteCount").value(1));

        mvc.perform(get(ideaUrl).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.votedByMe").value(true));
    }

    @Test
    void participantCanViewScheduleButCannotManageIt() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);
        TestUser participant = createParticipant(organizer, tripId);

        String scheduleUrl = "/api/v1/trips/" + tripId + "/schedule";

        MvcResult createResult = mvc.perform(post(scheduleUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                ideaId,
                                "2030-05-01T09:00:00+03:00",
                                "2030-05-01T11:00:00+03:00"
                        )))
                .andExpect(status().isCreated())
                .andReturn();

        ScheduleItemResponse item = jsonMapper.readValue(
                createResult.getResponse().getContentAsString(),
                ScheduleItemResponse.class
        );

        mvc.perform(get(scheduleUrl).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(item.id().toString()));

        UUID unscheduledIdeaId = createIdea(organizer, tripId);

        mvc.perform(post(scheduleUrl)
                        .session(participant.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                unscheduledIdeaId,
                                "2030-05-01T12:00:00+03:00",
                                "2030-05-01T13:00:00+03:00"
                        )))
                .andExpect(status().isForbidden());

        mvc.perform(patch(scheduleUrl + "/" + item.id())
                        .session(participant.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startsAt": "2030-05-01T12:00:00+03:00",
                              "endsAt": "2030-05-01T13:00:00+03:00"
                            }
                            """))
                .andExpect(status().isForbidden());

        mvc.perform(delete(scheduleUrl + "/" + item.id())
                        .session(participant.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isForbidden());
    }

    @Test
    void organizerCanRescheduleAndRemoveItem() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);
        String scheduleUrl = "/api/v1/trips/" + tripId + "/schedule";

        MvcResult createResult = mvc.perform(post(scheduleUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                ideaId,
                                "2030-05-01T09:00:00+03:00",
                                "2030-05-01T11:00:00+03:00"
                        )))
                .andExpect(status().isCreated())
                .andReturn();

        ScheduleItemResponse item = jsonMapper.readValue(
                createResult.getResponse().getContentAsString(),
                ScheduleItemResponse.class
        );

        mvc.perform(patch(scheduleUrl + "/" + item.id())
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startsAt": "2030-05-01T12:00:00+03:00",
                              "endsAt": "2030-05-01T14:00:00+03:00"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(item.id().toString()))
                .andExpect(jsonPath("$.ideaId").value(ideaId.toString()));

        MvcResult listResult = mvc.perform(get(scheduleUrl).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn();

        ScheduleItemResponse[] items = jsonMapper.readValue(
                listResult.getResponse().getContentAsString(),
                ScheduleItemResponse[].class
        );

        assertEquals(item.id(), items[0].id());
        assertEquals(Instant.parse("2030-05-01T09:00:00Z"), items[0].startsAt());
        assertEquals(Instant.parse("2030-05-01T11:00:00Z"), items[0].endsAt());

        mvc.perform(delete(scheduleUrl + "/" + item.id())
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get(scheduleUrl).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void scheduleItemRejectsInvalidTimeRange() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);
        String scheduleUrl = "/api/v1/trips/" + tripId + "/schedule";

        mvc.perform(post(scheduleUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                ideaId,
                                "2030-05-01T09:00:00+03:00",
                                "2030-05-01T09:00:00+03:00"
                        )))
                .andExpect(status().isBadRequest());

        mvc.perform(post(scheduleUrl)
                        .session(organizer.session())
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleJson(
                                ideaId,
                                "2030-04-30T09:00:00+03:00",
                                "2030-04-30T11:00:00+03:00"
                        )))
                .andExpect(status().isBadRequest());
    }

    private String scheduleJson(UUID ideaId, String startsAt, String endsAt) {
        return """
                {
                  "ideaId": "%s",
                  "startsAt": "%s",
                  "endsAt": "%s"
                }
                """.formatted(ideaId, startsAt, endsAt);
    }
}
