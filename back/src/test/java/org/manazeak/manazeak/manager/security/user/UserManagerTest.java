package org.manazeak.manazeak.manager.security.user;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.NewUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.ResetPasswordDataCreation;
import org.manazeak.manazeak.datacreation.security.user.UserTestConstants;
import org.manazeak.manazeak.entity.dto.user.NewUserDto;
import org.manazeak.manazeak.entity.dto.user.ResetPasswordDto;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.entity.security.Privilege;
import org.manazeak.manazeak.exception.MzkObjectNotFoundException;
import org.manazeak.manazeak.exception.MzkRuntimeException;
import org.manazeak.manazeak.mock.WithMockMzkUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithAnonymousUser;

import java.util.List;
import java.util.Optional;

/**
 * Test the {@link UserManager} class.
 */
class UserManagerTest extends AbstractManaZeakTest {

    @Autowired
    private UserManager userManager;

    @Autowired
    private MzkUserDataCreation mzkUserDataCreation;

    @Autowired
    private NewUserDataCreation newUserDataCreation;

    @Autowired
    private ResetPasswordDataCreation resetPasswordDataCreation;

    /**
     * Test that the current user is returned when a user is authenticated.
     */
    @Test
    @WithMockMzkUser
    void getCurrentUserTest() {
        MzkUser currentUser = userManager.getCurrentUser();
        Assertions.assertNotNull(currentUser, "The current user shouldn't be null.");
        Assertions.assertEquals(UserTestConstants.USERNAME, currentUser.getUsername(),
                "The username of the current user didn't match.");
    }

    /**
     * Test that an exception is thrown when there is no authenticated user.
     */
    @Test
    @WithAnonymousUser
    void getCurrentUserWithoutAuthTest() {
        try {
            userManager.getCurrentUser();
        } catch (MzkRuntimeException e) {
            return;
        }
        Assertions.fail("An exception should have been thrown for an anonymous user.");
    }

    /**
     * Test that a new user is correctly created and saved with an encoded password.
     */
    @Test
    void insertUserTest() {
        NewUserDto newUser = newUserDataCreation.createNewUserDto();
        MzkUser createdUser = userManager.insertUser(newUser);

        Assertions.assertNotNull(createdUser, "The created user shouldn't be null.");
        Assertions.assertEquals(newUser.getUsername(), createdUser.getUsername(),
                "The username didn't match.");
        Assertions.assertNotEquals(newUser.getPassword1(), createdUser.getPassword(),
                "The password should be encoded.");
        Assertions.assertTrue(createdUser.getIsActive(), "The user should be active.");
        Assertions.assertFalse(createdUser.getIsComplete(), "The user should not be complete.");
        Assertions.assertNotNull(createdUser.getCreationDate(), "The creation date should be set.");
        Assertions.assertNotNull(createdUser.getRole(), "The role should be set.");

        // Verify the user is in the database
        Optional<MzkUser> foundUser = userManager.findByUsername(newUser.getUsername());
        Assertions.assertTrue(foundUser.isPresent(), "The user should be found in the database.");
    }

    /**
     * Test finding a user by username when the user exists.
     */
    @Test
    void findByUsernameTest() {
        MzkUser createdUser = mzkUserDataCreation.createDefaultMzkUser();

        Optional<MzkUser> foundUser = userManager.findByUsername(UserTestConstants.USERNAME);
        Assertions.assertTrue(foundUser.isPresent(), "The user should be found.");
        Assertions.assertEquals(createdUser.getUserId(), foundUser.get().getUserId(),
                "The user IDs should match.");
    }

    /**
     * Test finding a user by username when the user doesn't exist.
     */
    @Test
    void findByUsernameNotFoundTest() {
        Optional<MzkUser> foundUser = userManager.findByUsername("non_existing_user_12345");
        Assertions.assertTrue(foundUser.isEmpty(), "The user should not be found.");
    }

    /**
     * Test getting a user by ID when the user exists.
     */
    @Test
    void getUserByIdTest() {
        MzkUser createdUser = mzkUserDataCreation.createDefaultMzkUser();

        MzkUser foundUser = userManager.getUserById(createdUser.getUserId());
        Assertions.assertNotNull(foundUser, "The user shouldn't be null.");
        Assertions.assertEquals(createdUser.getUserId(), foundUser.getUserId(),
                "The user IDs should match.");
        Assertions.assertEquals(UserTestConstants.USERNAME, foundUser.getUsername(),
                "The usernames should match.");
    }

    /**
     * Test getting a user by ID when the user doesn't exist.
     */
    @Test
    void getUserByIdNotFoundTest() {
        try {
            userManager.getUserById(99999L);
        } catch (MzkObjectNotFoundException e) {
            return;
        }
        Assertions.fail("An MzkObjectNotFoundException should have been thrown.");
    }

    /**
     * Test changing the current user's password.
     */
    @Test
    @WithMockMzkUser
    void changeCurrentUserPasswordTest() {
        MzkUser currentUser = userManager.getCurrentUser();
        String oldPassword = currentUser.getPassword();

        ResetPasswordDto passwordDto = resetPasswordDataCreation.createResetPasswordDto();
        userManager.changeCurrentUserPassword(passwordDto, currentUser);

        MzkUser updatedUser = userManager.getUserById(currentUser.getUserId());
        Assertions.assertNotEquals(oldPassword, updatedUser.getPassword(),
                "The password should have changed.");
        Assertions.assertNotEquals(UserTestConstants.NEW_PASS, updatedUser.getPassword(),
                "The password should be encoded.");
    }

    /**
     * Test getting privileges for a user.
     */
    @Test
    void getPrivilegeByUsernameTest() {
        mzkUserDataCreation.createDefaultMzkUser();

        List<Privilege> privileges = userManager.getPrivilegeByUsername(UserTestConstants.USERNAME);
        Assertions.assertNotNull(privileges, "The privileges list shouldn't be null.");
        Assertions.assertFalse(privileges.isEmpty(), "The user should have privileges.");
    }

    /**
     * Test saving a user.
     */
    @Test
    void saveUserTest() {
        MzkUser user = mzkUserDataCreation.generateMzkUser("_saved");
        userManager.saveUser(user);

        Optional<MzkUser> foundUser = userManager.findByUsername(user.getUsername());
        Assertions.assertTrue(foundUser.isPresent(), "The saved user should be found.");
    }
}
