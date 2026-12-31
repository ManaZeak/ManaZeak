package org.manazeak.manazeak.manager.security.user.badge;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.AbstractManaZeakTest;
import org.manazeak.manazeak.daos.security.BadgeDAO;
import org.manazeak.manazeak.datacreation.security.user.MzkUserDataCreation;
import org.manazeak.manazeak.datacreation.security.user.badge.BadgeDataCreation;
import org.manazeak.manazeak.entity.dto.user.badge.NewBadgeDto;
import org.manazeak.manazeak.entity.security.Badge;
import org.manazeak.manazeak.entity.security.MzkUser;
import org.manazeak.manazeak.exception.MzkObjectNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

/**
 * Test the {@link BadgeManager} class.
 * Note: getBadges and deleteBadge are already covered by BadgeServiceTest.
 * This class focuses on the unique BadgeManager operations.
 */
class BadgeManagerTest extends AbstractManaZeakTest {

    @Autowired
    private BadgeManager badgeManager;

    @Autowired
    private BadgeDAO badgeDAO;

    @Autowired
    private MzkUserDataCreation userDataCreation;

    @Autowired
    private BadgeDataCreation badgeDataCreation;

    /**
     * Test creating a badge.
     */
    @Test
    void createBadgeTest() {
        NewBadgeDto newBadge = new NewBadgeDto();
        newBadge.setLabel("Test Badge UT");

        badgeManager.createBadge(newBadge);

        // Find the badge we just created by its label
        List<Badge> badges = badgeDAO.getAllBadges();
        Badge created = badges.stream()
                .filter(b -> "Test Badge UT".equals(b.getLabel()))
                .findFirst()
                .orElse(null);
        Assertions.assertNotNull(created, "The badge should have been created.");
        Assertions.assertEquals("Test Badge UT", created.getLabel(), "The badge label didn't match.");
    }

    /**
     * Test getting a badge by ID when it exists.
     */
    @Test
    void getBadgeTest() {
        Badge badge = badgeDataCreation.createBadge();

        Badge foundBadge = badgeManager.getBadge(badge.getBadgeId());
        Assertions.assertNotNull(foundBadge, "The badge shouldn't be null.");
        Assertions.assertEquals(badge.getBadgeId(), foundBadge.getBadgeId(), "The badge IDs should match.");
        Assertions.assertEquals(BadgeDataCreation.BADGE_CONTENT, foundBadge.getLabel(),
                "The badge label didn't match.");
    }

    /**
     * Test getting a badge by ID when it doesn't exist.
     */
    @Test
    void getBadgeNotFoundTest() {
        try {
            badgeManager.getBadge(99999L);
        } catch (MzkObjectNotFoundException e) {
            return;
        }
        Assertions.fail("An MzkObjectNotFoundException should have been thrown.");
    }

    /**
     * Test associating a user to a badge.
     * Note: cleanJpa() is required here because the cached Badge entity has a null
     * mzkUserList collection. Without clear(), findById returns the cached entity
     * with an uninitialized collection, causing an NPE in associateUserToBadge.
     */
    @Test
    void associateUserToBadgeTest() {
        MzkUser user = userDataCreation.createDefaultMzkUser();
        Badge badge = badgeDataCreation.createBadge();
        cleanJpa();

        badgeManager.associateUserToBadge(user.getUserId(), badge.getBadgeId());
        cleanJpa();

        Badge updatedBadge = badgeManager.getBadge(badge.getBadgeId());
        Assertions.assertEquals(1, updatedBadge.getMzkUserList().size(),
                "The badge should have one associated user.");
        Assertions.assertTrue(
                updatedBadge.getMzkUserList().stream()
                        .anyMatch(u -> u.getUserId().equals(user.getUserId())),
                "The associated user ID didn't match.");
    }

    /**
     * Test deleting a non-existing badge.
     */
    @Test
    void deleteBadgeNotFoundTest() {
        try {
            badgeManager.deleteBadge(99999L);
        } catch (MzkObjectNotFoundException e) {
            return;
        }
        Assertions.fail("An MzkObjectNotFoundException should have been thrown.");
    }
}
