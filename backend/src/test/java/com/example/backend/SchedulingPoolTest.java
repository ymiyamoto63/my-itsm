package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

class SchedulingPoolTest extends ApiTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private ThreadPoolTaskScheduler scheduler;

    // why: a job waits while every scheduler thread runs another one, so a slow purge would delay escalations
    @Test
    void everyScheduledJobHasAThreadOfItsOwn() {
        long jobs = Arrays.stream(context.getBeanDefinitionNames())
                .map(name -> AopUtils.getTargetClass(context.getBean(name)))
                .distinct()
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .filter(method -> AnnotatedElementUtils.hasAnnotation(method, Scheduled.class))
                .count();

        assertThat(jobs).isPositive();
        assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize())
                .as("scheduler threads (spring.task.scheduling.pool.size)")
                .isGreaterThanOrEqualTo((int) jobs);
    }
}
