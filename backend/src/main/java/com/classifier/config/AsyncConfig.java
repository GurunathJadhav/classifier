package com.classifier.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.Executor;

@Configuration
public class AsyncConfig {

    @Value("${async.thread-pool.core-size:4}")
    private int coreSize;

    @Value("${async.thread-pool.max-size:8}")
    private int maxSize;

    @Value("${async.thread-pool.queue-capacity:200}")
    private int queueCapacity;

    @Value("${async.thread-pool.thread-name-prefix:classifier-}")
    private String prefix;

    @Bean(name = "classificationExecutor")
    public Executor classificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        executor.setMaxPoolSize(maxSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix(prefix);
        executor.initialize();
        return executor;
    }

    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(Math.max(2, coreSize));
        scheduler.setThreadNamePrefix("sqs-poller-");
        scheduler.initialize();
        return scheduler;
    }
}
