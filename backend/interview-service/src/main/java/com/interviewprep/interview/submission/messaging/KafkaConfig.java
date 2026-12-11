package com.interviewprep.interview.submission.messaging;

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

/** Same topic definitions as the worker (KafkaAdmin only creates what's missing, so start order doesn't matter). */
@Configuration(proxyBeanMethods = false)
public class KafkaConfig {

    @Bean
    KafkaAdmin.NewTopics executionTopics() {
        return new KafkaAdmin.NewTopics(
                topic(ExecutionTopics.REQUESTS, ExecutionTopics.REQUESTS_PARTITIONS),
                topic(ExecutionTopics.REQUESTS + ExecutionTopics.DLT_SUFFIX, ExecutionTopics.REQUESTS_PARTITIONS),
                topic(ExecutionTopics.RESULTS, ExecutionTopics.RESULTS_PARTITIONS),
                topic(ExecutionTopics.RESULTS + ExecutionTopics.DLT_SUFFIX, ExecutionTopics.RESULTS_PARTITIONS));
    }

    /**
     * A result that fails to apply (e.g. DB briefly down) is retried 3 times, then parked in the DLT; the sweeper still
     * resolves the submission, so the user is never stuck. Unparseable messages go straight to the DLT.
     */
    @Bean
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DefaultErrorHandler handler = new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafkaTemplate),
                new FixedBackOff(1000L, 3));
        handler.addNotRetryableExceptions(JacksonException.class);
        return handler;
    }

    private static NewTopic topic(String name, int partitions) {
        return TopicBuilder.name(name)
                .partitions(partitions)
                .replicas(1)
                .config(TopicConfig.MAX_MESSAGE_BYTES_CONFIG, String.valueOf(ExecutionTopics.MAX_MESSAGE_BYTES))
                .build();
    }
}
