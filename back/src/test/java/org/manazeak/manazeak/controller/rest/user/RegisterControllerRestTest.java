package org.manazeak.manazeak.controller.rest.user;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.daos.security.MzkUserDAO;
import org.manazeak.manazeak.datacreation.security.invite.InviteCodeDataCreation;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.NewUserDataCreation;
import org.manazeak.manazeak.entity.security.InviteCode;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link RegisterControllerRest}.
 */
class RegisterControllerRestTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private NewUserDataCreation newUserDataCreation;

    @Autowired
    private InviteCodeDataCreation inviteCodeDataCreation;

    @Autowired
    private MzkUserDAO userDAO;


    /**
     * Sets an anonymous authentication (simulates unauthenticated request).
     */
    private void setAnonymousAuth() {
        var auth = new AnonymousAuthenticationToken(
                "key", "anonymousUser",
                List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    /**
     * Test registering a new user with a valid invite code.
     */
    @Test
    void registerUserTest() throws Exception {
        setAnonymousAuth();

        // Given: a parent user with an active invite code
        MzkUser parent = userDataCreation.createDefaultMzkUser();
        InviteCode inviteCode = inviteCodeDataCreation.createInviteCode(null, parent);

        // Create a new user DTO with the invite code
        var newUser = newUserDataCreation.createNewUserDto();
        newUser.setUsername("new_registered_user");
        newUser.setInviteCode(inviteCode.getValue());

        String jsonBody = String.format(
                "{\"username\": \"%s\", \"password1\": \"%s\", \"password2\": \"%s\", \"inviteCode\": \"%s\"}",
                newUser.getUsername(), newUser.getPassword1(), newUser.getPassword2(), newUser.getInviteCode());

        // When: registering via the REST endpoint
        mockMvc.perform(post("/register/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                // Then: a JWT token is returned
                .andExpect(status().isOk());

        // And: the user was created in the database
        var createdUser = userDAO.getByUsername("new_registered_user");
        Assertions.assertTrue(createdUser.isPresent(), "The user should have been created.");
    }

    /**
     * Test registering with an invalid invite code returns an error.
     */
    @Test
    void registerUserInvalidInviteCodeTest() throws Exception {
        setAnonymousAuth();

        var newUser = newUserDataCreation.createNewUserDto();
        newUser.setUsername("new_user_invalid");
        newUser.setInviteCode("INVALID_CODE");

        String jsonBody = String.format(
                "{\"username\": \"%s\", \"password1\": \"%s\", \"password2\": \"%s\", \"inviteCode\": \"%s\"}",
                newUser.getUsername(), newUser.getPassword1(), newUser.getPassword2(), newUser.getInviteCode());

        // When: registering with an invalid invite code
        mockMvc.perform(post("/register/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                // Then: an error is returned
                .andExpect(status().isInternalServerError());

        // And: the user was NOT created
        var createdUser = userDAO.getByUsername("new_user_invalid");
        Assertions.assertTrue(createdUser.isEmpty(), "The user should not have been created.");
    }
}
