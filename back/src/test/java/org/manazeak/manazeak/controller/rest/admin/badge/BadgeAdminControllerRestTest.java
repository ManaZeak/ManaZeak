package org.manazeak.manazeak.controller.rest.admin.badge;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.daos.security.BadgeDAO;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.badge.BadgeDataCreation;
import org.manazeak.manazeak.entity.security.Badge;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Optional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link BadgeAdminControllerRest}.
 */
class BadgeAdminControllerRestTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private BadgeDataCreation badgeDataCreation;

    @Autowired
    private BadgeDAO badgeDAO;

    /**
     * Test associating a user to a badge with ADMV privilege.
     */
    @Test
    void linkBadgeToUserTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.ADMV);
        Badge badge = badgeDataCreation.createBadge();
        cleanJpa(); // Required: clears persistence context so Badge collection is initialized

        String jsonBody = String.format(
                "{\"userId\": %d, \"badgeId\": %d}",
                user.getUserId(), badge.getBadgeId());

        mockMvc.perform(post("/badge/associate/")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        // Verify the association was created
        Badge updatedBadge = badgeDAO.findById(badge.getBadgeId()).orElseThrow();
        Assertions.assertEquals(1, updatedBadge.getMzkUserList().size());
    }

    /**
     * Test deleting a badge with ADMV privilege.
     */
    @Test
    void deleteBadgeTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.ADMV);
        Badge badge = badgeDataCreation.createBadge();

        mockMvc.perform(post("/badge/delete/{badgeId}/", badge.getBadgeId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<Badge> deletedBadge = badgeDAO.findById(badge.getBadgeId());
        Assertions.assertTrue(deletedBadge.isEmpty(), "The badge should have been deleted.");
    }

    /**
     * Test deleting a badge without ADMV privilege is rejected.
     */
    @Test
    void deleteBadgeWithoutPrivilegeTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user); // No privileges
        Badge badge = badgeDataCreation.createBadge();

        mockMvc.perform(post("/badge/delete/{badgeId}/", badge.getBadgeId()))
                .andExpect(status().isInternalServerError());

        Optional<Badge> existingBadge = badgeDAO.findById(badge.getBadgeId());
        Assertions.assertTrue(existingBadge.isPresent(), "The badge should not have been deleted.");
    }
}
