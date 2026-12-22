package org.manazeak.manazeak.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * Test the {@link CastUtil} class.
 */
class CastUtilTest {

    /**
     * Test casting a list of strings to a list of objects.
     */
    @Test
    void castListTest() {
        List<String> input = List.of("a", "b", "c");
        List<Object> result = CastUtil.castList(Object.class, input);

        Assertions.assertEquals(3, result.size(), "The result should have 3 elements.");
        Assertions.assertEquals("a", result.get(0), "The first element didn't match.");
        Assertions.assertEquals("b", result.get(1), "The second element didn't match.");
        Assertions.assertEquals("c", result.get(2), "The third element didn't match.");
    }

    /**
     * Test casting a null iterable.
     */
    @Test
    void castListNullTest() {
        List<Object> result = CastUtil.castList(Object.class, null);
        Assertions.assertNotNull(result, "The result shouldn't be null.");
        Assertions.assertTrue(result.isEmpty(), "The result should be empty.");
    }

    /**
     * Test casting an empty iterable.
     */
    @Test
    void castListEmptyTest() {
        List<Object> result = CastUtil.castList(Object.class, List.of());
        Assertions.assertTrue(result.isEmpty(), "The result should be empty.");
    }

    /**
     * Test casting a valid string to integer.
     */
    @Test
    void castStringToIntTest() {
        Assertions.assertEquals(42, CastUtil.castStringToInt("42"), "The integer didn't match.");
        Assertions.assertEquals(-10, CastUtil.castStringToInt("-10"), "The negative integer didn't match.");
        Assertions.assertEquals(0, CastUtil.castStringToInt("0"), "The zero didn't match.");
    }

    /**
     * Test casting null or empty string to integer.
     */
    @Test
    void castStringToIntNullOrEmptyTest() {
        Assertions.assertNull(CastUtil.castStringToInt(null), "Null should return null.");
        Assertions.assertNull(CastUtil.castStringToInt(""), "Empty should return null.");
    }

    /**
     * Test casting a valid string to double.
     */
    @Test
    void castStringToDoubleTest() {
        Assertions.assertEquals(3.14, CastUtil.castStringToDouble("3.14"), "The double didn't match.");
        Assertions.assertEquals(-2.5, CastUtil.castStringToDouble("-2.5"), "The negative double didn't match.");
        Assertions.assertEquals(0.0, CastUtil.castStringToDouble("0"), "The zero didn't match.");
        Assertions.assertEquals(100.0, CastUtil.castStringToDouble("100"), "The integer-as-double didn't match.");
    }

    /**
     * Test casting null or empty string to double.
     */
    @Test
    void castStringToDoubleNullOrEmptyTest() {
        Assertions.assertNull(CastUtil.castStringToDouble(null), "Null should return null.");
        Assertions.assertNull(CastUtil.castStringToDouble(""), "Empty should return null.");
    }
}
