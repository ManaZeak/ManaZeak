package org.manazeak.manazeak.controller.rest.admin.thumb;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.controller.AbstractControllerTest;
import org.manazeak.manazeak.constant.security.PrivilegeEnum;
import org.manazeak.manazeak.daos.management.ThumbnailErrorDAO;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.entity.management.ThumbnailError;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.springframework.beans.factory.annotation.Autowired;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test for {@link ThumbErrorRestController}.
 */
class ThumbErrorRestControllerTest extends AbstractControllerTest {

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private ThumbnailErrorDAO thumbnailErrorDAO;

    /**
     * Creates a thumbnail error in the database.
     */
    private ThumbnailError createThumbnailError() {
        ThumbnailError error = new ThumbnailError();
        error.setError("Test thumbnail error");
        error.setProcessed(false);
        return thumbnailErrorDAO.save(error);
    }

    /**
     * Test marking a thumbnail error as processed with ADMV privilege.
     */
    @Test
    void markThumbnailErrorProcessedTest() throws Exception {
        MzkUser admin = userDataCreation.createDefaultMzkUser();
        setSecurityContext(admin, PrivilegeEnum.ADMV);
        ThumbnailError error = createThumbnailError();

        mockMvc.perform(post("/admin/thumb/{thumbErrorId}/processed/", error.getThumbErrId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));

        cleanJpa(); // Clear persistence context to see the updated value from DB
        ThumbnailError updated = thumbnailErrorDAO.findById(error.getThumbErrId()).orElseThrow();
        Assertions.assertTrue(updated.getProcessed(), "The thumbnail error should be marked as processed.");
    }
}
