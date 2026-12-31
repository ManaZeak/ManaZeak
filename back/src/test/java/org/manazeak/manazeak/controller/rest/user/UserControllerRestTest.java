package org.manazeak.manazeak.controller.rest.user;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.daos.security.MzkUserDAO;
import org.manazeak.manazeak.datacreation.security.invite.InviteCodeDataCreation;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.entity.security.InviteCode;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Optional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link UserControllerRest}.
 */
class UserControllerRestTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private MzkUserDAO userDAO;

    @Autowired
    private InviteCodeDataCreation inviteCodeDataCreation;

    /**
     * Creates a user that can be deleted (has an invite code with a parent).
     */
    private MzkUser createDeletableUser() {
        // Create a parent user with a unique username
        MzkUser parent = userDataCreation.generateMzkUser("_parent");
        userDAO.save(parent);
        // Create an invite code for the parent
        InviteCode inviteCode = inviteCodeDataCreation.createInviteCode(null, parent);
        // Create a target user linked to the invite code
        MzkUser target = userDataCreation.generateMzkUser("_target");
        target.setInviteCode(inviteCode);
        userDAO.save(target);
        return target;
    }

    /**
     * Test deleting a user with ADMV privilege.
     */
    @Test
    void deleteUserTest() throws Exception {
        MzkUser admin = userDataCreation.createDefaultMzkUser();
        setSecurityContext(admin, PrivilegeEnum.ADMV);

        MzkUser target = createDeletableUser();

        mockMvc.perform(post("/admin/user/delete/{userId}/", target.getUserId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<MzkUser> deletedUser = userDAO.findById(target.getUserId());
        Assertions.assertTrue(deletedUser.isEmpty(), "The user should have been deleted.");
    }

    /**
     * Test deactivating a user with ADMV privilege.
     */
    @Test
    void deactivateUserTest() throws Exception {
        MzkUser admin = userDataCreation.createDefaultMzkUser();
        setSecurityContext(admin, PrivilegeEnum.ADMV);

        MzkUser target = userDataCreation.generateMzkUser("_target");
        userDAO.save(target);

        mockMvc.perform(post("/admin/user/deactivate/{userId}/", target.getUserId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<MzkUser> deactivatedUser = userDAO.findById(target.getUserId());
        Assertions.assertTrue(deactivatedUser.isPresent());
        Assertions.assertFalse(deactivatedUser.get().getIsActive(),
                "The user should be deactivated.");
    }
}
