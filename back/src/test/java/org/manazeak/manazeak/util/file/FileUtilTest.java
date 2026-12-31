package org.manazeak.manazeak.util.file;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Test the {@link FileUtil} class.
 */
class FileUtilTest {

    @Test
    void createDirectoriesTest() throws IOException {
        Path tempDir = Files.createTempDirectory("fileutil-test");
        Path newDir = tempDir.resolve("subdir/nested");

        FileUtil.createDirectories(newDir);

        Assertions.assertTrue(Files.exists(newDir), "The directory should have been created.");
        Assertions.assertTrue(Files.isDirectory(newDir), "The path should be a directory.");

        // Clean up
        Files.deleteIfExists(newDir);
        Files.deleteIfExists(newDir.getParent());
        Files.deleteIfExists(tempDir);
    }

    @Test
    void createDirectoriesExistingTest() throws IOException {
        Path tempDir = Files.createTempDirectory("fileutil-test");

        // Should not throw when directory already exists
        FileUtil.createDirectories(tempDir);

        Assertions.assertTrue(Files.exists(tempDir), "The directory should still exist.");

        Files.deleteIfExists(tempDir);
    }

    @Test
    void deleteFileTest() throws IOException {
        Path tempDir = Files.createTempDirectory("fileutil-test");
        Path file = tempDir.resolve("test.txt");
        Files.createFile(file);

        Assertions.assertTrue(Files.exists(file), "The file should exist before deletion.");

        FileUtil.deleteFile(file);

        Assertions.assertFalse(Files.exists(file), "The file should have been deleted.");

        Files.deleteIfExists(tempDir);
    }

    @Test
    void deleteFileNonExistingTest() {
        // Should not throw when file doesn't exist
        FileUtil.deleteFile(Path.of("/non/existing/file.txt"));
    }

    @Test
    void writeBytesToFileTest() throws IOException {
        Path tempDir = Files.createTempDirectory("fileutil-test");
        Path file = tempDir.resolve("subdir/test.bin");
        byte[] data = {1, 2, 3, 4, 5};

        FileUtil.writeBytesToFile(file, data);

        Assertions.assertTrue(Files.exists(file), "The file should have been created.");
        byte[] written = Files.readAllBytes(file);
        Assertions.assertArrayEquals(data, written, "The written bytes should match.");

        Files.deleteIfExists(file);
        Files.deleteIfExists(file.getParent());
        Files.deleteIfExists(tempDir);
    }

    @Test
    void isAudioFileByExtensionTest() {
        Assertions.assertTrue(FileUtil.isAudioFileByExtension(Path.of("track.flac")),
                "FLAC should be audio.");
        Assertions.assertTrue(FileUtil.isAudioFileByExtension(Path.of("track.mp3")),
                "MP3 should be audio.");
        Assertions.assertFalse(FileUtil.isAudioFileByExtension(Path.of("image.jpg")),
                "JPG should not be audio.");
        Assertions.assertFalse(FileUtil.isAudioFileByExtension(Path.of("document.pdf")),
                "PDF should not be audio.");
        Assertions.assertFalse(FileUtil.isAudioFileByExtension(null),
                "Null should return false.");
    }

    @Test
    void isFileMp3Test() {
        Assertions.assertTrue(FileUtil.isFileMp3(Path.of("track.mp3")),
                "MP3 file should be detected.");
        Assertions.assertFalse(FileUtil.isFileMp3(Path.of("track.flac")),
                "FLAC should not be detected as MP3.");
        Assertions.assertFalse(FileUtil.isFileMp3(Path.of("image.jpg")),
                "JPG should not be detected as MP3.");
    }

    @Test
    void isCoverFileByExtensionTest() {
        Assertions.assertTrue(FileUtil.isCoverFileByExtension(Path.of("cover.jpg")),
                "JPG should be detected as cover.");
        Assertions.assertFalse(FileUtil.isCoverFileByExtension(Path.of("cover.png")),
                "PNG should not be detected as cover.");
        Assertions.assertFalse(FileUtil.isCoverFileByExtension(Path.of("track.mp3")),
                "MP3 should not be detected as cover.");
    }
}
