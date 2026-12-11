package com.interviewprep.interview.common.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Virtual-thread executor for background work (AI turns, evaluations). These tasks spend nearly all their time
 * waiting on the LLM or the database, which is exactly what virtual threads are for.
 */
@Configuration(proxyBeanMethods = false)
public class AsyncConfig {

    public static final String BACKGROUND_EXECUTOR = "backgroundExecutor";

    @Bean(name = BACKGROUND_EXECUTOR, destroyMethod = "close")
    ExecutorService backgroundExecutor() {
        return Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("bg-", 0).factory());
    }
}
