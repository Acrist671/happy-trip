package com.acrist.happytrip.api.auth;

import com.acrist.happytrip.api.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.Stream;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthApiTests extends ApiTestSupport {

    private static final String MY_TRIPS_URL = "/api/v1/users/me/trips";

    @Test
    void registrationCreatesUser() throws Exception {
        String email = newEmail();

        register(email, VALID_PASSWORD, VALID_DISPLAY_NAME)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isString())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.displayName").value(VALID_DISPLAY_NAME))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());
    }

    @ParameterizedTest(name = "{index}: invalid {0}")
    @MethodSource("invalidRegistrationData")
    void registrationRejectsInvalidField(
            String field,
            String email,
            String password,
            String displayName
    ) throws Exception {
        register(email, password, displayName)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith(field + ":"))));
    }

    static Stream<Arguments> invalidRegistrationData() {
        String email = "user@example.com";
        String longEmail = "a".repeat(50) + "@" + "b".repeat(50) + ".example.com";

        return Stream.of(
                arguments("email", null, VALID_PASSWORD, VALID_DISPLAY_NAME),
                arguments("password", email, null, VALID_DISPLAY_NAME),
                arguments("displayName", email, VALID_PASSWORD, null),
                arguments("email", "wrong-email", VALID_PASSWORD, VALID_DISPLAY_NAME),
                arguments("email", "", VALID_PASSWORD, VALID_DISPLAY_NAME),
                arguments("email", longEmail, VALID_PASSWORD, VALID_DISPLAY_NAME),
                arguments("password", email, "123", VALID_DISPLAY_NAME),
                arguments("password", email, "", VALID_DISPLAY_NAME),
                arguments("displayName", email, VALID_PASSWORD, ""),
                arguments("displayName", email, VALID_PASSWORD, "А".repeat(51))
        );
    }

    @Test
    void registrationRejectsDuplicateEmail() throws Exception {
        String email = newEmail();

        register(email, VALID_PASSWORD, VALID_DISPLAY_NAME)
                .andExpect(status().isCreated());

        register(email, "anotherPassword123", "Another User")
                .andExpect(status().isConflict());
    }

    @Test
    void loginRejectsInvalidPassword() throws Exception {
        String email = newEmail();

        register(email, VALID_PASSWORD, VALID_DISPLAY_NAME)
                .andExpect(status().isCreated());

        login(email, "wrongPassword123")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginCreatesSessionThatCanAccessProtectedEndpoint() throws Exception {
        mvc.perform(get(MY_TRIPS_URL))
                .andExpect(status().isUnauthorized());

        TestUser user = createUser();

        mvc.perform(get(MY_TRIPS_URL).session(user.session()))
                .andExpect(status().isOk());
    }
}
