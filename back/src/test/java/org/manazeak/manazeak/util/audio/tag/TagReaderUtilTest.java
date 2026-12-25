package org.manazeak.manazeak.util.audio.tag;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.entity.dto.audio.AudioFileContainerDto;
import org.manazeak.manazeak.exception.MzkTagException;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Test the {@link TagReaderUtil} class.
 */
class TagReaderUtilTest {

    private static final Path TEST_RESOURCES = Paths.get("src/test/resources/service/track");

    @Test
    void extractTagFromFlacTest() throws MzkTagException {
        Path flacFile = TEST_RESOURCES.resolve("test_track.flac");

        AudioFileContainerDto result = TagReaderUtil.extractTagFromAudioFile(flacFile);

        Assertions.assertNotNull(result, "The result should not be null.");
        Assertions.assertNotNull(result.getFileLocation(), "The file location should be set.");
        Assertions.assertNotNull(result.getHeaders(), "The headers should be set.");
    }

    @Test
    void extractTagFromMp3Test() throws MzkTagException {
        Path mp3File = TEST_RESOURCES.resolve("test_track.mp3");

        AudioFileContainerDto result = TagReaderUtil.extractTagFromAudioFile(mp3File);

        Assertions.assertNotNull(result, "The result should not be null.");
        Assertions.assertNotNull(result.getFileLocation(), "The file location should be set.");
        Assertions.assertNotNull(result.getHeaders(), "The headers should be set.");
    }

    @Test
    void extractTagFromNonExistentFileTest() {
        Path nonExistent = TEST_RESOURCES.resolve("non_existent.flac");

        try {
            TagReaderUtil.extractTagFromAudioFile(nonExistent);
        } catch (MzkTagException e) {
            return;
        }
        Assertions.fail("An MzkTagException should have been thrown for a non-existent file.");
    }
}
