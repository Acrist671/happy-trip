package com.acrist.happytrip.api.event;

import com.acrist.happytrip.api.support.ApiTestSupport;
import com.acrist.happytrip.service.EventInvitationService.CreatedInvitation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.when;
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
class EventApiTests extends ApiTestSupport {

    private static final String EVENTS = "/api/v1/events";
    private static final String EVENT = EVENTS + "/{eventId}";
    private static final String MY_EVENTS = "/api/v1/users/me/events";
    private static final String INVITATIONS = EVENT + "/invitations";
    private static final String PREVIEW = "/api/v1/event-invitations/{token}";
    private static final Instant NOW = Instant.parse("2030-05-01T12:00:00Z");
    private static final Instant START = Instant.parse("2030-05-01T16:00:00Z");

    @MockitoBean
    private Clock clock;

    @BeforeEach
    void setClock() {
        when(clock.instant()).thenReturn(NOW);
    }

    @Test
    void organizerIsCountedAndAnOutsiderCannotOpenTheEvent() throws Exception {
        TestUser organizer = createUser();
        TestUser outsider = createUser();

        create(organizer, NOW).andExpect(status().isBadRequest());
        UUID eventId = createEvent(organizer);

        mvc.perform(get(EVENT, eventId).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UPCOMING"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.members[0].displayName").value(VALID_DISPLAY_NAME))
                .andExpect(jsonPath("$.members[0].email").doesNotHaveJsonPath());
        mvc.perform(get(EVENT, eventId).session(outsider.session()))
                .andExpect(status().isNotFound());
        mvc.perform(get(MY_EVENTS).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(eventId.toString()));
        mvc.perform(get(MY_EVENTS).session(outsider.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void sameLinkWorksAfterOldStartWhenEventMovesLater() throws Exception {
        TestUser organizer = createUser();
        TestUser guest = createUser();
        UUID eventId = createEvent(organizer);
        CreatedInvitation invitation = invite(organizer, eventId);
        Instant later = START.plusSeconds(7200);

        move(organizer, eventId, later).andExpect(status().isOk());
        when(clock.instant()).thenReturn(START.plusSeconds(60));
        mvc.perform(get(PREVIEW, invitation.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startsAt").value(later.toString()))
                .andExpect(jsonPath("$.expiresAt").value(later.toString()))
                .andExpect(jsonPath("$.members").doesNotHaveJsonPath());

        accept(guest, invitation.token()).andExpect(status().isOk());
        accept(guest, invitation.token()).andExpect(status().isOk());
        mvc.perform(get(EVENT, eventId).session(guest.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(2));
        mvc.perform(get(MY_EVENTS).session(guest.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(eventId.toString()));
        move(guest, eventId, later.plusSeconds(60)).andExpect(status().isForbidden());
    }

    @Test
    void movingEventEarlierEndsTheLinkAtTheNewStart() throws Exception {
        TestUser organizer = createUser();
        TestUser guest = createUser();
        UUID eventId = createEvent(organizer);
        CreatedInvitation invitation = invite(organizer, eventId);
        Instant earlier = START.minusSeconds(3600);

        move(organizer, eventId, earlier).andExpect(status().isOk());
        mvc.perform(get(PREVIEW, invitation.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").value(earlier.toString()));

        when(clock.instant()).thenReturn(earlier);
        mvc.perform(get(PREVIEW, invitation.token())).andExpect(status().isNotFound());
        accept(guest, invitation.token()).andExpect(status().isNotFound());
        mvc.perform(get(MY_EVENTS).session(organizer.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("STARTED"));
    }

    @Test
    void movingEventExtendsOnlyTheCurrentInvitation() throws Exception {
        TestUser organizer = createUser();
        UUID eventId = createEvent(organizer);
        CreatedInvitation revoked = invite(organizer, eventId);
        mvc.perform(post(INVITATIONS, eventId).session(organizer.session()).with(csrf().asHeader()))
                .andExpect(status().isConflict());

        mvc.perform(delete(INVITATIONS + "/{invitationId}", eventId, revoked.id())
                        .session(organizer.session()).with(csrf().asHeader()))
                .andExpect(status().isNoContent());
        CreatedInvitation active = invite(organizer, eventId);
        Instant later = START.plusSeconds(3600);

        move(organizer, eventId, later).andExpect(status().isOk());
        mvc.perform(get(PREVIEW, revoked.token())).andExpect(status().isNotFound());
        mvc.perform(get(PREVIEW, active.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").value(later.toString()));
    }

    @Test
    void onlyOrganizerCanCompleteStartedEventAndMembersKeepAccess() throws Exception {
        TestUser organizer = createUser();
        TestUser participant = createUser();
        TestUser outsider = createUser();
        UUID eventId = createEvent(organizer);
        CreatedInvitation invitation = invite(organizer, eventId);
        accept(participant, invitation.token()).andExpect(status().isOk());

        complete(organizer, eventId).andExpect(status().isConflict());

        when(clock.instant()).thenReturn(START);
        complete(participant, eventId).andExpect(status().isForbidden());
        complete(outsider, eventId).andExpect(status().isNotFound());
        complete(organizer, eventId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.memberCount").value(2));

        when(clock.instant()).thenReturn(START.plusSeconds(60));
        complete(organizer, eventId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(post(EVENT + "/cancel", eventId).session(organizer.session()).with(csrf().asHeader()))
                .andExpect(status().isConflict());
        mvc.perform(get(EVENT, eventId).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mvc.perform(get(MY_EVENTS).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("COMPLETED"));
    }

    @Test
    void cancelledEventStaysVisibleButJoiningAndEditingAreClosed() throws Exception {
        TestUser organizer = createUser();
        TestUser participant = createUser();
        TestUser outsider = createUser();
        UUID eventId = createEvent(organizer);
        CreatedInvitation invitation = invite(organizer, eventId);
        accept(participant, invitation.token()).andExpect(status().isOk());

        mvc.perform(post(EVENT + "/cancel", eventId).session(organizer.session()).with(csrf().asHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get(PREVIEW, invitation.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        mvc.perform(get(EVENT, eventId).session(participant.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        accept(outsider, invitation.token()).andExpect(status().isConflict());
        move(organizer, eventId, START.plusSeconds(3600)).andExpect(status().isConflict());
        when(clock.instant()).thenReturn(START.plusSeconds(60));
        complete(organizer, eventId).andExpect(status().isConflict());
    }

    private ResultActions complete(TestUser user, UUID eventId) throws Exception {
        return mvc.perform(post(EVENT + "/complete", eventId).session(user.session()).with(csrf().asHeader()));
    }

    private ResultActions create(TestUser organizer, Instant start) throws Exception {
        return mvc.perform(post(EVENTS).session(organizer.session()).with(csrf().asHeader())
                .contentType(APPLICATION_JSON)
                .content("""
                        {"title":"Боулинг","venue":"Клуб","startsAt":"%s","timeZone":"Europe/Moscow"}
                        """.formatted(start)));
    }

    private UUID createEvent(TestUser organizer) throws Exception {
        var response = create(organizer, START).andExpect(status().isCreated()).andReturn().getResponse();
        return UUID.fromString(jsonMapper.readTree(response.getContentAsByteArray()).path("id").asString());
    }

    private CreatedInvitation invite(TestUser organizer, UUID eventId) throws Exception {
        var response = mvc.perform(post(INVITATIONS, eventId).session(organizer.session()).with(csrf().asHeader()))
                .andExpect(status().isCreated()).andReturn().getResponse();
        return jsonMapper.readValue(response.getContentAsByteArray(), CreatedInvitation.class);
    }

    private ResultActions accept(TestUser guest, String token) throws Exception {
        return mvc.perform(post(PREVIEW + "/accept", token).session(guest.session()).with(csrf().asHeader()));
    }

    private ResultActions move(TestUser organizer, UUID eventId, Instant startsAt) throws Exception {
        return mvc.perform(patch(EVENT, eventId).session(organizer.session()).with(csrf().asHeader())
                .contentType(APPLICATION_JSON).content("""
                        {"startsAt":"%s"}
                        """.formatted(startsAt)));
    }
}
