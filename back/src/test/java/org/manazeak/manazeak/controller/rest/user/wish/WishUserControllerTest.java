package org.manazeak.manazeak.controller.rest.user.wish;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.daos.security.WishDAO;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.wish.WishDataCreation;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.entity.security.Wish;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Optional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link WishUserController}.
 */
class WishUserControllerTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private WishDataCreation wishDataCreation;

    @Autowired
    private WishDAO wishDAO;

    /**
     * Test deleting a wish for the current user via the REST endpoint.
     */
    @Test
    void deleteCurrentUserWishTest() throws Exception {
        // Given: a user with WISH privilege and a wish
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.WISH);
        Wish wish = wishDataCreation.createWishForUser(user);

        // When: deleting the wish via the REST endpoint
        mockMvc.perform(post("/wish/delete/{wishId}/", wish.getWishId()))
                // Then: the response is OK and contains a success notification
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        // And: the wish was deleted from the database
        Optional<Wish> deletedWish = wishDAO.findById(wish.getWishId());
        Assertions.assertTrue(deletedWish.isEmpty(), "The wish should have been deleted.");
    }

    /**
     * Test deleting a wish without the WISH privilege returns a security error.
     */
    @Test
    void deleteWishWithoutPrivilegeTest() throws Exception {
        // Given: a user WITHOUT WISH privilege and a wish
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user); // No privileges
        Wish wish = wishDataCreation.createWishForUser(user);

        // When: deleting the wish via the REST endpoint
        mockMvc.perform(post("/wish/delete/{wishId}/", wish.getWishId()))
                // Then: a server error is returned (security exception)
                .andExpect(status().isInternalServerError());

        // And: the wish was NOT deleted
        Optional<Wish> existingWish = wishDAO.findById(wish.getWishId());
        Assertions.assertTrue(existingWish.isPresent(), "The wish should not have been deleted.");
    }

    /**
     * Test deleting a non-existing wish returns a server error
     * (the RestExceptionHandler returns 500 for all exceptions).
     */
    @Test
    void deleteNonExistingWishTest() throws Exception {
        // Given: a user with WISH privilege
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.WISH);

        // When: deleting a wish that doesn't exist
        mockMvc.perform(post("/wish/delete/{wishId}/", 99999L))
                // Then: a server error is returned (RestExceptionHandler returns 500)
                .andExpect(status().isInternalServerError());
    }
}
