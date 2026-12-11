package com.interviewprep.interview.interviewer;

import com.interviewprep.interview.common.persistence.Ids;
import com.interviewprep.interview.interviewer.guard.SolutionLeakGuard;
import com.interviewprep.interview.interviewer.llm.InterviewerLlm;
import com.interviewprep.interview.interviewer.llm.LlmPrompt;
import com.interviewprep.interview.interviewer.llm.ScriptedInterviewerLlm;
import com.interviewprep.interview.interviewer.prompt.ActionInput;
import com.interviewprep.interview.interviewer.prompt.InterviewContext;
import com.interviewprep.interview.interviewer.prompt.InterviewContextBuilder;
import com.interviewprep.interview.interviewer.prompt.InterviewerAction;
import com.interviewprep.interview.interviewer.prompt.Prompts;
import com.interviewprep.interview.realtime.SessionEventPublisher;
import com.interviewprep.interview.realtime.SessionEventType;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import com.interviewprep.interview.session.service.SessionService;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * One interviewer turn: build context → stream the reply token by token over STOMP → guard against code leaks →
 * persist under the streamed id → send the authoritative final text.
 *
 * <pre>
 * AI_MESSAGE_START {messageId}
 * AI_MESSAGE_CHUNK {messageId, delta}   × n   (stops early if the leak guard fires)
 * AI_MESSAGE_DONE  {messageId, content} (final text: the client replaces whatever was streamed)
 * </pre>
 *
 * Failure policy: if the LLM errors or times out, the scripted interviewer answers instead. The interview never
 * stalls because of the model.
 */
@Component
public class AiTurnRunner {

    private static final Logger log = LoggerFactory.getLogger(AiTurnRunner.class);
    private static final int MAX_REPLY_CHARS = 2000;

    private final InterviewContextBuilder contextBuilder;
    private final InterviewerLlm llm;
    private final ScriptedInterviewerLlm scripted = new ScriptedInterviewerLlm();
    private final SolutionLeakGuard guard = new SolutionLeakGuard();
    private final SessionService sessions;
    private final SessionEventPublisher realtime;

    public AiTurnRunner(InterviewContextBuilder contextBuilder, InterviewerLlm llm, SessionService sessions,
            SessionEventPublisher realtime) {
        this.contextBuilder = contextBuilder;
        this.llm = llm;
        this.sessions = sessions;
        this.realtime = realtime;
    }

    /** @return false if nothing was said (the session is over and this isn't the closing line) */
    public boolean speak(UUID sessionId, InterviewerAction action, ActionInput input) {
        InterviewContext ctx = contextBuilder.build(sessionId);
        if (!ctx.phase().isActive() && action != InterviewerAction.WRAP_UP) {
            return false;
        }
        LlmPrompt prompt = new LlmPrompt(Prompts.system(ctx), Prompts.user(ctx, action, input), action, ctx, input);
        UUID messageId = Ids.uuidV7();
        realtime.publish(sessionId, SessionEventType.AI_MESSAGE_START, Map.of("messageId", messageId));

        String text = generate(sessionId, messageId, prompt);
        MessageView saved = sessions.appendAiMessage(sessionId, messageId, text);
        realtime.publish(sessionId, SessionEventType.AI_MESSAGE_DONE, Map.of(
                "messageId", saved.id(), "content", saved.content(), "phase", saved.phase(),
                "createdAt", saved.createdAt()));
        return true;
    }

    private String generate(UUID sessionId, UUID messageId, LlmPrompt prompt) {
        String text;
        try {
            StringBuilder streamed = new StringBuilder();
            AtomicBoolean leaked = new AtomicBoolean();
            llm.stream(prompt, chunk -> {
                streamed.append(chunk);
                if (guard.looksLikeCode(streamed)) {
                    leaked.set(true);
                    return false; // stop generating, and don't forward this chunk
                }
                realtime.publish(sessionId, SessionEventType.AI_MESSAGE_CHUNK,
                        Map.of("messageId", messageId, "delta", chunk));
                return true;
            });
            text = leaked.get() ? regenerateWithoutCode(prompt) : streamed.toString();
        } catch (RuntimeException e) {
            log.warn("LLM failed for session {} ({}), using the scripted interviewer: {}", sessionId,
                    prompt.action(), e.getMessage());
            text = scripted.render(prompt.action(), prompt.context(), prompt.input());
        }
        text = text == null ? "" : text.strip();
        if (text.isEmpty()) {
            text = scripted.render(prompt.action(), prompt.context(), prompt.input());
        }
        return text.length() > MAX_REPLY_CHARS ? text.substring(0, MAX_REPLY_CHARS) + "..." : text;
    }

    /** One non-streaming retry under a stricter rule; if that still contains code, a safe canned line. */
    private String regenerateWithoutCode(LlmPrompt prompt) {
        log.info("Solution-leak guard fired ({}); regenerating", prompt.action());
        try {
            String retry = llm.complete(prompt.withExtraSystemRule(Prompts.NO_CODE_RULE));
            if (!guard.looksLikeCode(retry)) {
                return retry;
            }
        } catch (RuntimeException e) {
            log.warn("Regeneration failed: {}", e.getMessage());
        }
        return Prompts.SAFE_FALLBACK;
    }

    public InterviewerLlm llm() {
        return llm;
    }
}
