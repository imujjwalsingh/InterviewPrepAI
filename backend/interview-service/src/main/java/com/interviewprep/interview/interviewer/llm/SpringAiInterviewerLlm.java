package com.interviewprep.interview.interviewer.llm;

import java.time.Duration;
import java.util.Optional;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;

/**
 * The interviewer through Spring AI's ChatClient. With the Anthropic provider, Spring AI calls Claude through the
 * official Anthropic Java SDK. Streaming uses {@code .stream().content()} (a Reactor Flux of text deltas);
 * {@code takeWhile} cancels the upstream request as soon as the sink says stop.
 */
public class SpringAiInterviewerLlm implements InterviewerLlm {

    private static final Logger log = LoggerFactory.getLogger(SpringAiInterviewerLlm.class);

    private final ChatClient chatClient;
    private final String name;
    private final Duration timeout;

    public SpringAiInterviewerLlm(ChatModel chatModel, String name, Duration timeout) {
        this.chatClient = ChatClient.create(chatModel);
        this.name = name;
        this.timeout = timeout;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String stream(LlmPrompt prompt, Predicate<String> sink) {
        StringBuilder accepted = new StringBuilder();
        chatClient.prompt()
                .system(prompt.system())
                .user(prompt.user())
                .stream()
                .content()
                .takeWhile(sink)
                .doOnNext(accepted::append)
                .blockLast(timeout);
        return accepted.toString();
    }

    @Override
    public String complete(LlmPrompt prompt) {
        String content = chatClient.prompt().system(prompt.system()).user(prompt.user()).call().content();
        return content == null ? "" : content;
    }

    @Override
    public <T> Optional<T> structured(LlmPrompt prompt, Class<T> type) {
        try {
            return Optional.ofNullable(chatClient.prompt().system(prompt.system()).user(prompt.user()).call()
                    .entity(type));
        } catch (RuntimeException e) {
            log.warn("Structured {} call failed: {}", type.getSimpleName(), e.getMessage());
            return Optional.empty();
        }
    }
}
