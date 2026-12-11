package com.interviewprep.interview.interviewer.llm;

import com.interviewprep.interview.interviewer.InterviewerProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Chooses the interviewer implementation from what Spring AI auto-configured. With
 * {@code spring.ai.model.chat=none} (the default) there is no ChatModel and the scripted interviewer runs, so the
 * whole product works without an API key; set INTERVIEWPREP_CHAT_PROVIDER=anthropic + ANTHROPIC_API_KEY for Claude.
 * Exactly one {@link InterviewerLlm} bean exists (tests replace it with a @Primary fake).
 */
@Configuration(proxyBeanMethods = false)
public class LlmConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmConfig.class);

    @Bean
    InterviewerLlm interviewerLlm(ObjectProvider<ChatModel> chatModels, InterviewerProperties properties,
            Environment env) {
        ChatModel chatModel = chatModels.getIfUnique();
        if (chatModel == null) {
            log.warn("No chat provider configured (spring.ai.model.chat=none): using the scripted interviewer. "
                    + "Set INTERVIEWPREP_CHAT_PROVIDER=anthropic and ANTHROPIC_API_KEY to use Claude.");
            return new ScriptedInterviewerLlm();
        }
        String provider = env.getProperty("spring.ai.model.chat", "unknown");
        String model = env.getProperty("spring.ai.anthropic.chat.model", "default");
        log.info("AI interviewer powered by {}/{}", provider, model);
        return new SpringAiInterviewerLlm(chatModel, provider + "/" + model, properties.streamTimeout());
    }
}
