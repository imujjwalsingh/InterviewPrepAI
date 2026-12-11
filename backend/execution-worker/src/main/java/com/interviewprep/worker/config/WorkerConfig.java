package com.interviewprep.worker.config;

import com.interviewprep.worker.execution.ExecutionService;
import com.interviewprep.worker.execution.ExecutionSlots;
import com.interviewprep.worker.execution.RecentExecutions;
import com.interviewprep.worker.judge.Judge;
import com.interviewprep.worker.language.LanguageProfiles;
import com.interviewprep.worker.sandbox.ContainerRuntime;
import com.interviewprep.worker.sandbox.ProcessRunner;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the plain-Java execution core (kept free of Spring annotations so unit tests construct it directly). */
@Configuration(proxyBeanMethods = false)
public class WorkerConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    ProcessRunner processRunner() {
        return new ProcessRunner();
    }

    @Bean
    Judge judge(WorkerProperties properties) {
        return new Judge(properties.limits().displayOutputBytes());
    }

    @Bean
    ExecutionSlots executionSlots(WorkerProperties properties) {
        return new ExecutionSlots(properties.maxParallelExecutions());
    }

    @Bean
    RecentExecutions recentExecutions() {
        return new RecentExecutions(10_000);
    }

    @Bean
    ExecutionService executionService(ContainerRuntime runtime, LanguageProfiles profiles, Judge judge,
            ExecutionSlots slots, RecentExecutions recent, WorkerProperties properties, Clock clock) {
        return new ExecutionService(runtime, profiles, judge, slots, recent, properties, clock);
    }
}
