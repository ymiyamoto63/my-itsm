package com.example.backend.integration.automation.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class WebhookDispatchTest {

    private final WebhookDispatch dispatch = new WebhookDispatch(1, 1);

    private final List<String> ran = new CopyOnWriteArrayList<>();

    private final CountDownLatch release = new CountDownLatch(1);

    private final CountDownLatch started = new CountDownLatch(1);

    @AfterEach
    void stop() {
        release.countDown();
        dispatch.destroy();
    }

    private void blockTheThread() throws InterruptedException {
        dispatch.dispatch(() -> {
            started.countDown();
            await(release);
            ran.add("blocking");
        });
        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void awaitIdle() throws InterruptedException {
        for (int i = 0; i < 500 && !dispatch.isIdle(); i++) {
            Thread.sleep(10);
        }
        assertThat(dispatch.isIdle()).isTrue();
    }

    @Test
    void aWebhookGoesOutOnAThreadOfItsOwnWhileTheCallerCarriesOn() throws InterruptedException {
        String caller = Thread.currentThread().getName();

        blockTheThread();

        assertThat(dispatch.isIdle()).isFalse();
        dispatch.dispatch(() -> ran.add(Thread.currentThread().getName()));
        release.countDown();
        awaitIdle();
        assertThat(ran).hasSize(2).last().isNotEqualTo(caller);
    }

    @Test
    void aWebhookBeyondTheWaitingRoomIsLeftForTheRetry() throws InterruptedException {
        blockTheThread();
        dispatch.dispatch(() -> ran.add("waiting"));

        dispatch.dispatch(() -> ran.add("dropped"));

        release.countDown();
        awaitIdle();
        assertThat(ran).containsExactly("blocking", "waiting");
    }

    @Test
    void aFailedSendDoesNotStopTheNextOne() throws InterruptedException {
        dispatch.dispatch(() -> {
            throw new IllegalStateException("the database is gone");
        });
        dispatch.dispatch(() -> ran.add("next"));

        awaitIdle();
        assertThat(ran).containsExactly("next");
    }

    @Test
    void nothingGoesOutOnceTheApplicationStops() throws InterruptedException {
        dispatch.destroy();

        dispatch.dispatch(() -> ran.add("after stop"));

        awaitIdle();
        assertThat(ran).isEmpty();
    }
}
