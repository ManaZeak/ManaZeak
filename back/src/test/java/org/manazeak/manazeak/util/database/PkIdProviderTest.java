package org.manazeak.manazeak.util.database;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Test the {@link PkIdProvider} class.
 */
class PkIdProviderTest {

    @Test
    void singletonTest() {
        PkIdProvider provider1 = PkIdProvider.singleton();
        PkIdProvider provider2 = PkIdProvider.singleton();

        Assertions.assertSame(provider1, provider2, "The singleton should return the same instance.");
    }

    @Test
    void singletonThreadLocalTest() {
        PkIdProvider provider = PkIdProvider.singleton();
        Assertions.assertNotNull(provider, "The singleton should not be null.");
    }

    @Test
    void setPoolSizeNullTest() {
        PkIdProvider provider = PkIdProvider.singleton();

        try {
            provider.setPoolSize(String.class, null);
        } catch (IllegalArgumentException e) {
            return;
        }
        Assertions.fail("An IllegalArgumentException should have been thrown for null pool size.");
    }

    @Test
    void setPoolSizeZeroTest() {
        PkIdProvider provider = PkIdProvider.singleton();

        try {
            provider.setPoolSize(String.class, 0);
        } catch (IllegalArgumentException e) {
            return;
        }
        Assertions.fail("An IllegalArgumentException should have been thrown for zero pool size.");
    }

    @Test
    void setPoolSizeNegativeTest() {
        PkIdProvider provider = PkIdProvider.singleton();

        try {
            provider.setPoolSize(String.class, -10);
        } catch (IllegalArgumentException e) {
            return;
        }
        Assertions.fail("An IllegalArgumentException should have been thrown for negative pool size.");
    }

    @Test
    void setPoolSizePositiveTest() {
        PkIdProvider provider = PkIdProvider.singleton();

        // Should not throw for positive values
        provider.setPoolSize(String.class, 100);
        provider.setPoolSize(String.class, 1);
    }
}
