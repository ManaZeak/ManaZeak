package org.manazeak.manazeak.controller.rest.user;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.daos.security.MzkUserDAO;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.ResetPasswordDataCreation;
import org.manazeak.manazeak.entity.dto.user.ResetPasswordDto;
import org.manazeak.manazeak.entity.dto.user.ResetUserPasswordDto;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link ResetPasswordController}.
 */
class ResetPasswordControllerTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private MzkUserDAO userDAO;

    @Autowired
    private ResetPasswordDataCreation resetPasswordDataCreation;

    /**
     * Test changing the current user's password with PLAY privilege.
     */
    @Test
    void changeCurrentUserPasswordTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.PLAY);
        String oldPassword = user.getPassword();

        ResetPasswordDto dto = resetPasswordDataCreation.createResetPasswordDto();
        String jsonBody = String.format(
                "{\"newPassword1\": \"%s\", \"newPassword2\": \"%s\"}",
                dto.getPassword1(), dto.getPassword2());

        mockMvc.perform(post("/resetPassword/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        MzkUser updatedUser = userDAO.findById(user.getUserId()).orElseThrow();
        Assertions.assertNotEquals(oldPassword, updatedUser.getPassword(),
                "The password should have changed.");
    }

    /**
     * Test changing a user's password as admin with ADMV privilege.
     */
    @Test
    void changeUserPasswordTest() throws Exception {
        MzkUser admin = userDataCreation.createDefaultMzkUser();
        setSecurityContext(admin, PrivilegeEnum.ADMV);

        MzkUser target = userDataCreation.generateMzkUser("_target");
        userDAO.save(target);
        String oldPassword = target.getPassword();

        ResetUserPasswordDto dto = resetPasswordDataCreation.createResetUserPasswordDto(target.getUserId());
        String jsonBody = String.format(
                "{\"password\": \"%s\", \"userId\": %d}",
                dto.getPassword(), dto.getUserId());

        mockMvc.perform(post("/resetUserPassword/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        MzkUser updatedUser = userDAO.findById(target.getUserId()).orElseThrow();
        Assertions.assertNotEquals(oldPassword, updatedUser.getPassword(),
                "The password should have changed.");
    }

    /**
     * Test changing password without PLAY privilege is rejected.
     */
    @Test
    void changeCurrentUserPasswordWithoutPrivilegeTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user); // No privileges

        ResetPasswordDto dto = resetPasswordDataCreation.createResetPasswordDto();
        String jsonBody = String.format(
                "{\"newPassword1\": \"%s\", \"newPassword2\": \"%s\"}",
                dto.getPassword1(), dto.getPassword2());

        mockMvc.perform(post("/resetPassword/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isInternalServerError());
    }
}
