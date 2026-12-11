package com.interviewprep.worker.config;

import com.interviewprep.contract.ExecutionTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.core.JacksonException;

/**
 * Topics are declared by both services with identical settings (KafkaAdmin only creates missing ones), so either can
 * start first.
 */
@Configuration(proxyBeanMethods = false)
public class KafkaConfig {

    @Bean
    KafkaAdmin.NewTopics executionTopics() {
        return new KafkaAdmin.NewTopics(
                requests(ExecutionTopics.REQUESTS), requests(ExecutionTopics.REQUESTS + ExecutionTopics.DLT_SUFFIX),
                results(ExecutionTopics.RESULTS), results(ExecutionTopics.RESULTS + ExecutionTopics.DLT_SUFFIX));
    }

    /**
     * The listener only throws for poison messages (unparseable JSON) or when the result can't be published.
     * Unparseable → straight to the DLT; publish failures → one retry, then DLT. Candidate-code failures never throw:
     * they are verdicts.
     */
    @Bean
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DefaultErrorHandler handler = new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafkaTemplate),
                new FixedBackOff(2000L, 1));
        handler.addNotRetryableExceptions(JacksonException.class, IllegalArgumentException.class);
        return handler;
    }

    private static NewTopic requests(String name) {
        return TopicBuilder.name(name)
                .partitions(ExecutionTopics.REQUESTS_PARTITIONS)
                .replicas(1)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(ExecutionTopics.MAX_MESSAGE_BYTES))
                .build();
    }

    private static NewTopic results(String name) {
        return TopicBuilder.name(name)
                .partitions(ExecutionTopics.RESULTS_PARTITIONS)
                .replicas(1)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(ExecutionTopics.MAX_MESSAGE_BYTES))
                .build();
    }
}
