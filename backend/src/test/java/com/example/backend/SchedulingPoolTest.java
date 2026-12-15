package com.example.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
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
        long jobs = cronsOf(context).size();

        assertThat(jobs).isPositive();
        assertThat(scheduler.getScheduledThreadPoolExecutor().getCorePoolSize())
                .as("scheduler threads (spring.task.scheduling.pool.size)")
                .isGreaterThanOrEqualTo((int) jobs);
    }

    // why: cached contexts live until the JVM ends, and a job firing as the databases stop fails the build
    @Test
    void noScheduledJobRunsDuringTheTests() {
        assertThat(cronsOf(context)).isNotEmpty().containsOnly("-");
    }

    static List<String> cronsOf(ApplicationContext context) {
        return Arrays.stream(context.getBeanDefinitionNames())
                .map(name -> AopUtils.getTargetClass(context.getBean(name)))
                .distinct()
                .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
                .map(method -> AnnotatedElementUtils.findMergedAnnotation(method, Scheduled.class))
                .filter(Objects::nonNull)
                .map(scheduled -> context.getEnvironment().resolvePlaceholders(scheduled.cron()))
                .toList();
    }
}
