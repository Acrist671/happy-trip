package com.acrist.happytrip.api.invitation;

import com.acrist.happytrip.api.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class InvitationApiTests extends ApiTestSupport {

    @Test
    void guestCanPreviewTripFromInvitation() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        var invitation = createInvitation(organizer, tripId);

        mvc.perform(get("/api/v1/invitations/{token}", invitation.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Test Trip"))
                .andExpect(jsonPath("$.city").value("Moscow"))
                .andExpect(jsonPath("$.startDate").value("2030-05-01"))
                .andExpect(jsonPath("$.endDate").value("2030-05-05"));
    }

    @Test
    void acceptingInvitationTwiceCreatesOneMembership() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        var invitation = createInvitation(organizer, tripId);
        TestUser invitee = createUser();

        acceptInvitation(invitee, invitation.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(tripId.toString()));

        acceptInvitation(invitee, invitation.token())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tripId").value(tripId.toString()));

        mvc.perform(get("/api/v1/users/me/trips").session(invitee.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].trip.id").value(tripId.toString()))
                .andExpect(jsonPath("$[0].role").value("PARTICIPANT"));
    }

    @Test
    void revokedInvitationCannotBePreviewedOrAccepted() throws Exception {
        TestUser organizer = createUser();
        UUID tripId = createTrip(organizer);
        var invitation = createInvitation(organizer, tripId);
        TestUser invitee = createUser();

        mvc.perform(delete("/api/v1/trips/{tripId}/invitations/{invitationId}",
                        tripId, invitation.id())
                        .session(organizer.session())
                        .with(csrf().asHeader()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/v1/invitations/{token}", invitation.token()))
                .andExpect(status().isNotFound());

        acceptInvitation(invitee, invitation.token())
                .andExpect(status().isNotFound());

        mvc.perform(get("/api/v1/users/me/trips").session(invitee.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
