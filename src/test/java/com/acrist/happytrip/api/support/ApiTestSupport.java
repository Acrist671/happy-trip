package com.acrist.happytrip.api.support;

import com.acrist.happytrip.service.TripInvitationService.CreatedInvitation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.http.MediaType.APPLICATION_JSON;

public abstract class ApiTestSupport {

    protected static final String VALID_PASSWORD = "password123";
    protected static final String VALID_DISPLAY_NAME = "Test user";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JsonMapper jsonMapper;

    protected static String newEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    protected ResultActions register(String email, String password, String displayName)
            throws Exception {
        var body = jsonMapper.createObjectNode()
                .put("email", email)
                .put("password", password)
                .put("displayName", displayName);

        return mvc.perform(post("/api/v1/auth/register")
                .contentType(APPLICATION_JSON)
                .content(jsonMapper.writeValueAsBytes(body)));
    }

    protected ResultActions login(String email, String password) throws Exception {
        var body = jsonMapper.createObjectNode()
                .put("email", email)
                .put("password", password);

        return mvc.perform(post("/api/v1/auth/login")
                .with(csrf().asHeader())
                .contentType(APPLICATION_JSON)
                .content(jsonMapper.writeValueAsBytes(body)));
    }

    protected TestUser createUser() throws Exception {
        String email = newEmail();

        register(email, VALID_PASSWORD, VALID_DISPLAY_NAME)
                .andExpect(status().isCreated());

        MvcResult result = login(email, VALID_PASSWORD)
                .andExpect(status().isNoContent())
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);

        return new TestUser(email, session);
    }

    protected UUID createTrip(TestUser user) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/trips")
                        .session(user.session())
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Test Trip",
                                  "city": "Moscow",
                                  "timeZone": "Europe/Moscow",
                                  "startDate": "2030-05-01",
                                  "endDate": "2030-05-05"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        return idFromLocation(result);
    }

    protected UUID createIdea(TestUser user, UUID tripId) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/trips/{tripId}/ideas", tripId)
                        .session(user.session())
                        .with(csrf().asHeader())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Test Idea",
                                  "description": "Test description",
                                  "estimatedCost": null,
                                  "currency": null,
                                  "url": null
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        return idFromLocation(result);
    }

    protected CreatedInvitation createInvitation(TestUser organizer, UUID tripId) throws Exception {
        MvcResult result = mvc.perform(post("/api/v1/trips/{tripId}/invitations", tripId)
                .session(organizer.session())
                .with(csrf().asHeader()))
                .andExpect(status().isCreated())
                .andReturn();

        return jsonMapper.readValue(
                result.getResponse().getContentAsByteArray(),
                CreatedInvitation.class
        );
    }

    protected ResultActions acceptInvitation(TestUser user, String token) throws Exception {
        return mvc.perform(post("/api/v1/invitations/{token}/accept", token)
                .session(user.session())
                .with(csrf().asHeader()));
    }

    protected TestUser createParticipant(TestUser organizer, UUID tripId) throws Exception {
        CreatedInvitation invitation = createInvitation(organizer, tripId);
        TestUser participant = createUser();

        acceptInvitation(participant, invitation.token())
                .andExpect(status().isOk());

        return participant;
    }

    private UUID idFromLocation(MvcResult result) {
        String location = result.getResponse().getHeader("Location");
        assertNotNull(location);

        String path = URI.create(location).getPath();
        return UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
    }

    protected record TestUser(String email, MockHttpSession session) {}
}
