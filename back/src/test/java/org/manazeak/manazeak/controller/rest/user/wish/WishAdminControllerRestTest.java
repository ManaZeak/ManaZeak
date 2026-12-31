package org.manazeak.manazeak.controller.rest.user.wish;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.constant.security.WishStatusEnum;
import org.manazeak.manazeak.controller.AbstractControllerTest;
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
 * Integration test for {@link WishAdminControllerRest}.
 */
class WishAdminControllerRestTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private WishDataCreation wishDataCreation;

    @Autowired
    private WishDAO wishDAO;

    /**
     * Test accepting a wish (status → OK) with WISR privilege.
     */
    @Test
    void acceptWishTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.WISR);
        Wish wish = wishDataCreation.createWishForUser(user);

        mockMvc.perform(post("/admin/wish/accept/{wishId}/", wish.getWishId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<Wish> updatedWish = wishDAO.findById(wish.getWishId());
        Assertions.assertTrue(updatedWish.isPresent());
        Assertions.assertEquals(WishStatusEnum.OK.getStatusId(),
                updatedWish.get().getWishStatus().getWishStatusId());
    }

    /**
     * Test rejecting a wish (status → NOK) with WISR privilege.
     */
    @Test
    void rejectWishTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.WISR);
        Wish wish = wishDataCreation.createWishForUser(user);

        mockMvc.perform(post("/admin/wish/reject/{wishId}/", wish.getWishId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<Wish> updatedWish = wishDAO.findById(wish.getWishId());
        Assertions.assertTrue(updatedWish.isPresent());
        Assertions.assertEquals(WishStatusEnum.NOK.getStatusId(),
                updatedWish.get().getWishStatus().getWishStatusId());
    }

    /**
     * Test resetting a wish (status → TODO) with WISR privilege.
     */
    @Test
    void resetWishTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.WISR);
        Wish wish = wishDataCreation.createWishForUser(user);

        mockMvc.perform(post("/admin/wish/reset/{wishId}/", wish.getWishId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<Wish> updatedWish = wishDAO.findById(wish.getWishId());
        Assertions.assertTrue(updatedWish.isPresent());
        Assertions.assertEquals(WishStatusEnum.TODO.getStatusId(),
                updatedWish.get().getWishStatus().getWishStatusId());
    }

    /**
     * Test deleting a wish with WISR privilege.
     */
    @Test
    void deleteWishTest() throws Exception {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        setSecurityContext(user, PrivilegeEnum.WISR);
        Wish wish = wishDataCreation.createWishForUser(user);

        mockMvc.perform(post("/admin/wish/delete/{wishId}/", wish.getWishId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        Optional<Wish> deletedWish = wishDAO.findById(wish.getWishId());
        Assertions.assertTrue(deletedWish.isEmpty(), "The wish should have been deleted.");
    }
}
