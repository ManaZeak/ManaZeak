package org.manazeak.manazeak.util;

import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.manazeak.manazeak.exception.MzkRuntimeException;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
public final class ThreadUtils {

    private ThreadUtils() {
    }

    /**
     * Wait for submitted tasks to finish after shutdown has been requested.
     *
     * @param executor The executor to wait for.
     * @param taskName The task description for diagnostics.
     */
    public static void awaitExecutorTermination(@NonNull final ExecutorService executor, @NonNull String taskName) {
        if (!executor.isShutdown()) {
            throw new MzkRuntimeException("Call shutdown() before waiting for " + taskName);
        }

        // Waiting for the threads to finish.
        try {
            if (!executor.awaitTermination(Long.MAX_VALUE, TimeUnit.SECONDS)) {
                throw new MzkRuntimeException("The timeout for the " + taskName);
            }
        } catch (InterruptedException e) {
            log.error("Thread interrupted during the {}.", taskName, e);
            Thread.currentThread().interrupt();
        }
    }

}
