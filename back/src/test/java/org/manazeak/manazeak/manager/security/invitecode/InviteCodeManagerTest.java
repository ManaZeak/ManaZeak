package org.manazeak.manazeak.manager.security.invitecode;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.daos.security.InviteCodeDAO;
import org.manazeak.manazeak.datacreation.security.invite.InviteCodeConstants;
import org.manazeak.manazeak.datacreation.security.invite.InviteCodeDataCreation;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.entity.security.InviteCode;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Optional;

/**
 * Test the {@link InviteCodeManager} class.
 */
class InviteCodeManagerTest extends AbstractManaZeakTest {

    @Autowired
    private InviteCodeManager inviteCodeManager;

    @Autowired
    private InviteCodeDAO inviteCodeDAO;

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private InviteCodeDataCreation inviteCodeDataCreation;

    /**
     * Test using a valid invite code.
     */
    @Test
    void useInviteCodeTest() {
        // Create a user who owns an invite code
        MzkUser parent = userDataCreation.createDefaultMzkUser();
        InviteCode inviteCode = inviteCodeDataCreation.createInviteCode(null, parent);

        // Create a new user that will use the invite code
        MzkUser newUser = userDataCreation.generateMzkUser("_new");

        inviteCodeManager.useInviteCode(inviteCode.getValue(), newUser);

        // Verify the invite code is now inactive
        Optional<InviteCode> usedCode = inviteCodeDAO.findById(inviteCode.getInviteCodeId());
        Assertions.assertTrue(usedCode.isPresent(), "The invite code should still exist.");
        Assertions.assertFalse(usedCode.get().getIsActive(), "The invite code should be inactive.");

        // Verify the new user has the invite code set
        Assertions.assertNotNull(newUser.getInviteCode(), "The new user should have an invite code.");
        Assertions.assertEquals(inviteCode.getInviteCodeId(), newUser.getInviteCode().getInviteCodeId(),
                "The invite code should be linked to the new user.");
    }

    /**
     * Test using a non-existent invite code.
     */
    @Test
    void useInviteCodeNotFoundTest() {
        MzkUser newUser = userDataCreation.generateMzkUser("_new");

        try {
            inviteCodeManager.useInviteCode("NON_EXISTENT_CODE", newUser);
        } catch (MzkRuntimeException e) {
            return;
        }
        Assertions.fail("An MzkRuntimeException should have been thrown.");
    }

    /**
     * Test using a deactivated invite code.
     */
    @Test
    void useDeactivatedInviteCodeTest() {
        userDataCreation.createDefaultMzkUser();
        inviteCodeDataCreation.createDeactivatedInviteCode();

        MzkUser newUser = userDataCreation.generateMzkUser("_new");

        try {
            inviteCodeManager.useInviteCode(InviteCodeConstants.VALUE, newUser);
        } catch (MzkRuntimeException e) {
            return;
        }
        Assertions.fail("An MzkRuntimeException should have been thrown for a deactivated invite code.");
    }

    /**
     * Test generating a new invite code for a user.
     */
    @Test
    void generateInviteCodeTest() {
        MzkUser user = userDataCreation.createDefaultMzkUser();

        inviteCodeManager.generateInviteCode(user);

        // Verify a new invite code was created for the user
        List<InviteCode> inviteCodes = inviteCodeDAO.getInviteCodesByParent(user);
        Assertions.assertFalse(inviteCodes.isEmpty(), "The user should have an invite code.");
        InviteCode generatedCode = inviteCodes.getFirst();
        Assertions.assertTrue(generatedCode.getIsActive(), "The generated invite code should be active.");
        Assertions.assertNotNull(generatedCode.getValue(), "The invite code should have a value.");
        Assertions.assertEquals(user.getUserId(), generatedCode.getParent().getUserId(),
                "The invite code should be linked to the user.");
    }

    /**
     * Test deleting an invite code.
     */
    @Test
    void deleteInviteCodeTest() {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        InviteCode inviteCode = inviteCodeDataCreation.createInviteCode(null, user);

        inviteCodeManager.deleteInviteCode(inviteCode);

        Optional<InviteCode> deletedCode = inviteCodeDAO.findById(inviteCode.getInviteCodeId());
        Assertions.assertTrue(deletedCode.isEmpty(), "The invite code should have been deleted.");
    }
}
