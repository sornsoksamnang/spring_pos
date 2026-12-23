package com.samang.pos.pos_system.support;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Runs the same request twice with the two overlapping, as when a button is pressed on two tills at once. */
public final class Overlap {
    private static final long HEAD_START_MS = 400;

    private Overlap() {
    }

    /**
     * The first run stays uncommitted while the second one starts, so the second only behaves
     * if it waits for the first. Returns what the second run threw, or null if it went through.
     */
    public static Throwable run(PlatformTransactionManager transactionManager, Runnable action) {
        CountDownLatch firstHasRun = new CountDownLatch(1);
        CompletableFuture<Throwable> second = CompletableFuture.supplyAsync(() -> {
            try {
                if (!firstHasRun.await(10, TimeUnit.SECONDS)) {
                    return new IllegalStateException("The first run never finished");
                }
                action.run();
                return null;
            } catch (Throwable t) {
                return t;
            }
        });
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            action.run();
            firstHasRun.countDown();
            try {
                Thread.sleep(HEAD_START_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        return second.orTimeout(15, TimeUnit.SECONDS).join();
    }
}
