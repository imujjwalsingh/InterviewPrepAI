package com.interviewprep.contract;

/** Kafka topic names and sizing, shared so producer and consumer can never disagree. */
public final class ExecutionTopics {

    /** interview-service → workers. Partition count is the upper bound on parallel worker consumers. */
    public static final String REQUESTS = "code-execution-requests";
    public static final int REQUESTS_PARTITIONS = 6;

    /** workers → interview-service. */
    public static final String RESULTS = "code-execution-results";
    public static final int RESULTS_PARTITIONS = 3;

    /** Requests carry test cases inline, so they can be larger than Kafka's 1 MB default. */
    public static final int MAX_MESSAGE_BYTES = 8 * 1024 * 1024;

    public static final String DLT_SUFFIX = ".DLT";

    private ExecutionTopics() {
    }
}
