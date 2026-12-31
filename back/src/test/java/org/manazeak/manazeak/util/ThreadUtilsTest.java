package org.manazeak.manazeak.util;

import org.junit.jupiter.api.Test;
import org.manazeak.manazeak.exception.MzkRuntimeException;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ThreadUtilsTest {

    @Test
    void waitsForPendingTasksAfterShutdown() throws InterruptedException {
        ExecutorService executor = mock(ExecutorService.class);
        when(executor.isShutdown()).thenReturn(true);
        when(executor.awaitTermination(Long.MAX_VALUE, TimeUnit.SECONDS)).thenReturn(true);

        ThreadUtils.awaitExecutorTermination(executor, "thumbnail generation");

        verify(executor).awaitTermination(Long.MAX_VALUE, TimeUnit.SECONDS);
    }

    @Test
    void rejectsExecutorStillAcceptingTasks() throws InterruptedException {
        ExecutorService executor = mock(ExecutorService.class);
        when(executor.awaitTermination(Long.MAX_VALUE, TimeUnit.SECONDS)).thenReturn(true);

        assertThrows(MzkRuntimeException.class,
                () -> ThreadUtils.awaitExecutorTermination(executor, "thumbnail generation"));
    }
}
