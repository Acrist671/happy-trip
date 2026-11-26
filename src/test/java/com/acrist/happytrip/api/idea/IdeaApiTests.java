package com.acrist.happytrip.api.idea;

import com.acrist.happytrip.api.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class IdeaApiTests extends ApiTestSupport {

    private static final String IDEAS_URL = "/api/v1/trips/{tripId}/ideas";
    private static final String IDEA_URL = IDEAS_URL + "/{ideaId}";

    @Test
    void authorCanChangeTitleWithoutChangingDescription() throws Exception {
        TestUser author = createUser();
        UUID tripId = createTrip(author);
        UUID ideaId = createIdea(author, tripId);

        mvc.perform(patch(IDEA_URL, tripId, ideaId)
                .session(author.session())
                .with(csrf().asHeader())
                .contentType("application/json")
                .content("""
                        {"title": "Museum visit"}
                        """))
                .andExpect(status().isOk());

        mvc.perform(get(IDEA_URL, tripId, ideaId)
                .session(author.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(ideaId.toString()))
                .andExpect(jsonPath("$.title")
                        .value("Museum visit"))
                .andExpect(jsonPath("$.description")
                        .value("Test description"));
    }

    @Test
    void authorCanDeleteIdea() throws Exception {
        TestUser author = createUser();
        UUID tripId = createTrip(author);
        UUID ideaId = createIdea(author, tripId);

        mvc.perform(delete(IDEA_URL, tripId, ideaId)
                        .session(author.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get(IDEA_URL, tripId, ideaId).session(author.session()))
                .andExpect(status().isNotFound());
    }

    @Test
    void participantCanSeeIdeaButCannotUpdateOrDeleteIt() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        UUID ideaId = createIdea(organizer, tripId);
        TestUser participant = createParticipant(organizer, tripId);

        mvc.perform(get(IDEAS_URL, tripId).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ideaId.toString()));

        mvc.perform(patch(IDEA_URL, tripId, ideaId)
                        .session(participant.session())
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"title": "Changed by another participant"}
                                """))
                .andExpect(status().isForbidden());

        mvc.perform(delete(IDEA_URL, tripId, ideaId)
                        .session(participant.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isForbidden());

        mvc.perform(get(IDEA_URL, tripId, ideaId).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Idea"));
    }
}
