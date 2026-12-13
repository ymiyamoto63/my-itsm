package com.example.backend.integration.automation.application;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class WebhookDispatch implements DisposableBean {

    static final int THREADS = 2;

    static final int WAITING = 1000;

    private static final Logger LOG = LoggerFactory.getLogger(WebhookDispatch.class);

    private final ThreadPoolExecutor executor;

    private final AtomicInteger pending = new AtomicInteger();

    @Autowired
    WebhookDispatch() {
        this(THREADS, WAITING);
    }

    WebhookDispatch(int threads, int waiting) {
        this.executor = new ThreadPoolExecutor(
                threads,
                threads,
                0,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(waiting),
                Thread.ofPlatform().name("webhook-", 1).factory());
    }

    void dispatch(Runnable send) {
        pending.incrementAndGet();
        try {
            executor.execute(() -> {
                try {
                    send.run();
                } catch (RuntimeException e) {
                    LOG.info("WEBHOOK_DISPATCH_FAILED the webhook goes out with the next retry", e);
                } finally {
                    pending.decrementAndGet();
                }
            });
        } catch (RejectedExecutionException e) {
            pending.decrementAndGet();
            LOG.info("WEBHOOK_DISPATCH_FULL the webhook goes out with the next retry");
        }
    }

    public boolean isIdle() {
        return pending.get() == 0;
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
