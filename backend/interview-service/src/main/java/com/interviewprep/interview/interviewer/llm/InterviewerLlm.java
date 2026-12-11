package com.interviewprep.interview.interviewer.llm;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Port to the language model. Implementations: Spring AI (Claude by default; provider chosen by properties) and a
 * scripted interviewer that needs no API key. Mocked in tests.
 */
public interface InterviewerLlm {

    /** e.g. "anthropic/claude-opus-5-5" or "scripted"; stored with evaluations for traceability. */
    String name();

    /**
     * Streams a reply chunk by chunk. {@code sink} returns false to stop generation early (e.g. the leak guard fired).
     *
     * @return the text that was accepted by the sink
     * @throws RuntimeException on provider errors/timeouts; the caller falls back to the scripted interviewer
     */
    String stream(LlmPrompt prompt, Predicate<String> sink);

    /** One-shot, non-streaming completion. */
    String complete(LlmPrompt prompt);

    /** Structured output mapped onto a record. Empty when the implementation can't produce it (scripted mode). */
    <T> Optional<T> structured(LlmPrompt prompt, Class<T> type);
}
