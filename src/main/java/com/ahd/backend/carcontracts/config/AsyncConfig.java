package com.ahd.backend.carcontracts.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

@Configuration
@EnableAsync
public class AsyncConfig {

    /** Push notifications are sent off the request thread so Firebase latency never slows an API call. */
    @Bean(name = "fcmExecutor")
    public Executor fcmExecutor() {
        org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor ex =
                new org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor();
        ex.setCorePoolSize(2);
        ex.setMaxPoolSize(4);
        ex.setQueueCapacity(1000);
        ex.setThreadNamePrefix("fcm-");
        // if the queue is ever full, send on the caller thread rather than drop the notification
        ex.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        ex.initialize();
        return ex;
    }

    @Bean(name = "auditExecutor")
    public Executor auditExecutor() {
        return Executors.newSingleThreadExecutor();
    }
}
