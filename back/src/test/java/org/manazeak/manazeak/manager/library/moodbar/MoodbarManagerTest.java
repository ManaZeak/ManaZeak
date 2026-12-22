package org.manazeak.manazeak.manager.library.moodbar;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.constant.file.FileExtensionEnum;
import org.manazeak.manazeak.constant.file.ResourcePathEnum;
import org.manazeak.manazeak.constant.library.moodbar.MoodbarSizeEnum;

import java.nio.file.Path;

/**
 * Test the {@link MoodbarManager} class.
 */
class MoodbarManagerTest {

    /**
     * Test that the moodbar location is correctly built for the LOW size.
     */
    @Test
    void getMoodbarLocationLowTest() {
        Path location = MoodbarManager.getMoodbarLocation("abc123", MoodbarSizeEnum.LOW);

        Path expected = ResourcePathEnum.MOOD_FOLDER.getPath()
                .resolve(MoodbarSizeEnum.LOW.getFolderName())
                .resolve("abc123" + FileExtensionEnum.WEBP.getExtension());

        Assertions.assertEquals(expected, location, "The moodbar location didn't match.");
    }

    /**
     * Test that the moodbar location is correctly built for the HIGH size.
     */
    @Test
    void getMoodbarLocationHighTest() {
        Path location = MoodbarManager.getMoodbarLocation("def456", MoodbarSizeEnum.HIGH);

        Path expected = ResourcePathEnum.MOOD_FOLDER.getPath()
                .resolve(MoodbarSizeEnum.HIGH.getFolderName())
                .resolve("def456" + FileExtensionEnum.WEBP.getExtension());

        Assertions.assertEquals(expected, location, "The moodbar location didn't match.");
    }

    /**
     * Test that the moodbar location is correctly built for the ULTRA size.
     */
    @Test
    void getMoodbarLocationUltraTest() {
        Path location = MoodbarManager.getMoodbarLocation("ghi789", MoodbarSizeEnum.ULTRA);

        Path expected = ResourcePathEnum.MOOD_FOLDER.getPath()
                .resolve(MoodbarSizeEnum.ULTRA.getFolderName())
                .resolve("ghi789" + FileExtensionEnum.WEBP.getExtension());

        Assertions.assertEquals(expected, location, "The moodbar location didn't match.");
    }

    /**
     * Test that different moodbar hashes produce different locations.
     */
    @Test
    void getMoodbarLocationDifferentHashTest() {
        Path location1 = MoodbarManager.getMoodbarLocation("hash1", MoodbarSizeEnum.LOW);
        Path location2 = MoodbarManager.getMoodbarLocation("hash2", MoodbarSizeEnum.LOW);

        Assertions.assertNotEquals(location1, location2, "Different hashes should produce different locations.");
    }

    /**
     * Test that different sizes produce different locations for the same hash.
     */
    @Test
    void getMoodbarLocationDifferentSizeTest() {
        Path locationLow = MoodbarManager.getMoodbarLocation("samehash", MoodbarSizeEnum.LOW);
        Path locationHigh = MoodbarManager.getMoodbarLocation("samehash", MoodbarSizeEnum.HIGH);

        Assertions.assertNotEquals(locationLow, locationHigh,
                "Different sizes should produce different locations.");
    }
}
