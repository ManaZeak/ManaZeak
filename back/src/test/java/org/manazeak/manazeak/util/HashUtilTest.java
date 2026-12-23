package org.manazeak.manazeak.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Test the {@link HashUtil} class.
 */
class HashUtilTest {

    /**
     * Test MD5 hash of a known value.
     * MD5("hello") = 5d41402abc4b2a76b9719d911017c592
     */
    @Test
    void getMd5HashLowerTest() {
        String hash = HashUtil.getMd5HashLower("hello");
        Assertions.assertEquals("5d41402abc4b2a76b9719d911017c592", hash,
                "The MD5 hash didn't match.");
    }

    /**
     * Test MD5 hash is uppercase.
     */
    @Test
    void getMd5HashUpperTest() {
        String hash = HashUtil.getMd5Hash("hello");
        Assertions.assertEquals("5D41402ABC4B2A76B9719D911017C592", hash,
                "The MD5 hash should be uppercase.");
    }

    /**
     * Test MD5 hash of an empty string.
     * MD5("") = d41d8cd98f00b204e9800998ecf8427e
     */
    @Test
    void getMd5HashEmptyTest() {
        String hash = HashUtil.getMd5HashLower("");
        Assertions.assertEquals("d41d8cd98f00b204e9800998ecf8427e", hash,
                "The MD5 hash of empty string didn't match.");
    }

    /**
     * Test MD5 hash with StringBuilder.
     */
    @Test
    void getMd5HashStringBuilderTest() {
        StringBuilder sb = new StringBuilder("hello");
        String hash = HashUtil.getMd5Hash(sb);
        Assertions.assertEquals("5D41402ABC4B2A76B9719D911017C592", hash,
                "The MD5 hash from StringBuilder didn't match.");
    }

    /**
     * Test that different inputs produce different hashes.
     */
    @Test
    void getMd5HashDifferentInputsTest() {
        String hash1 = HashUtil.getMd5HashLower("hello");
        String hash2 = HashUtil.getMd5HashLower("world");
        Assertions.assertNotEquals(hash1, hash2, "Different inputs should produce different hashes.");
    }

    /**
     * Test that the same input always produces the same hash.
     */
    @Test
    void getMd5HashDeterministicTest() {
        String hash1 = HashUtil.getMd5HashLower("test");
        String hash2 = HashUtil.getMd5HashLower("test");
        Assertions.assertEquals(hash1, hash2, "The same input should produce the same hash.");
    }
}
