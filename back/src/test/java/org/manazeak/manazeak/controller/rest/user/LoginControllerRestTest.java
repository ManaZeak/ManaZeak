package org.manazeak.manazeak.controller.rest.user;

import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.NewUserDataCreation;
import org.manazeak.manazeak.entity.dto.user.NewUserDto;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.manager.security.user.UserManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link LoginControllerRest}.
 */
class LoginControllerRestTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private NewUserDataCreation newUserDataCreation;

    @Autowired
    private UserManager userManager;

    /**
     * Test the simple test endpoint.
     */
    @Test
    void testEndpointTest() throws Exception {
        mockMvc.perform(get("/test/"))
                .andExpect(status().isOk())
                .andExpect(content().string("test"));
    }

    /**
     * Test login with valid credentials returns a JWT token.
     */
    @Test
    void loginTest() throws Exception {
        // Given: a user with an encoded password
        NewUserDto newUser = newUserDataCreation.createNewUserDto();
        userManager.insertUser(newUser);

        String jsonBody = String.format(
                "{\"username\": \"%s\", \"password\": \"%s\"}",
                newUser.getUsername(), newUser.getPassword1());

        // When: logging in via the REST endpoint
        mockMvc.perform(post("/login/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                // Then: a JWT token is returned
                .andExpect(status().isOk());
    }

    /**
     * Test login with invalid credentials returns an error.
     */
    @Test
    void loginInvalidCredentialsTest() throws Exception {
        // Given: a user with an encoded password
        NewUserDto newUser = newUserDataCreation.createNewUserDto();
        userManager.insertUser(newUser);

        String jsonBody = String.format(
                "{\"username\": \"%s\", \"password\": \"wrong_password\"}",
                newUser.getUsername());

        // When: logging in with wrong password
        mockMvc.perform(post("/login/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                // Then: an error is returned
                .andExpect(status().isInternalServerError());
    }

    /**
     * Test renewing a token with PLAY privilege.
     */
    @Test
    void renewTokenTest() throws Exception {
        // Given: an authenticated user with PLAY privilege
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.PLAY);

        // When: renewing the token
        mockMvc.perform(get("/renew-token/"))
                // Then: a new token is returned
                .andExpect(status().isOk());
    }

    /**
     * Test renewing a token without PLAY privilege is rejected.
     */
    @Test
    void renewTokenWithoutPrivilegeTest() throws Exception {
        // Given: an authenticated user without PLAY privilege
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user); // No privileges

        // When: renewing the token
        mockMvc.perform(get("/renew-token/"))
                // Then: an error is returned
                .andExpect(status().isInternalServerError());
    }
}
