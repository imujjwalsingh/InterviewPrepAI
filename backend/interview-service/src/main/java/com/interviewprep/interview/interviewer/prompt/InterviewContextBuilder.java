package com.interviewprep.interview.interviewer.prompt;

import com.interviewprep.interview.interviewer.InterviewerProperties;
import com.interviewprep.interview.interviewer.llm.InterviewerLlm;
import com.interviewprep.interview.interviewer.llm.LlmPrompt;
import com.interviewprep.interview.problem.service.ProblemCatalogService;
import com.interviewprep.interview.problem.service.ProblemModels.InterviewerBrief;
import com.interviewprep.interview.session.domain.MessageRole;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import com.interviewprep.interview.session.service.SessionModels.SessionState;
import com.interviewprep.interview.session.service.SessionService;
import com.interviewprep.interview.submission.service.SubmissionService;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Builds a bounded context for one interviewer turn: rolling summary + last N lines of the transcript, the latest code
 * (truncated) with a diff summary since the interviewer last spoke, and the run/submit history. Keeping the prompt
 * bounded keeps latency and cost flat over a 45-minute session.
 */
@Component
public class InterviewContextBuilder {

    private static final Logger log = LoggerFactory.getLogger(InterviewContextBuilder.class);
    private static final int DIGEST_LINE_CHARS = 160;
    private static final int SUMMARY_MAX_CHARS = 2500;

    private final SessionService sessions;
    private final ProblemCatalogService catalog;
    private final SubmissionService submissions;
    private final InterviewerLlm llm;
    private final InterviewerProperties properties;
    private final Clock clock;

    public InterviewContextBuilder(SessionService sessions, ProblemCatalogService catalog,
            SubmissionService submissions, InterviewerLlm llm, InterviewerProperties properties, Clock clock) {
        this.sessions = sessions;
        this.catalog = catalog;
        this.submissions = submissions;
        this.llm = llm;
        this.properties = properties;
        this.clock = clock;
    }

    public InterviewContext build(UUID sessionId) {
        SessionState session = sessions.state(sessionId);
        InterviewerBrief problem = catalog.brief(session.problemId());
        List<MessageView> all = sessions.messages(sessionId);

        int windowStart = Math.max(0, all.size() - properties.recentMessages());
        String summary = session.conversationSummary();
        int summarized = Math.min(session.summarizedMessageCount(), windowStart);
        if (windowStart - summarized >= properties.summarizeAfter()) {
            summary = summarize(summary, all.subList(summarized, windowStart));
            sessions.updateConversationSummary(sessionId, summary, windowStart);
        }

        Instant now = clock.instant();
        String code = session.latestCode();
        return new InterviewContext(session, problem, summary, all.subList(windowStart, all.size()), all,
                truncate(code, properties.maxCodeChars()), diffSinceLastAiMessage(sessionId, all, code),
                submissions.records(sessionId), session.minutesElapsed(now), session.minutesLeft(now));
    }

    /** Folds lines that scrolled out of the window into the running summary (LLM, or a plain digest offline). */
    private String summarize(String previous, List<MessageView> lines) {
        String transcript = Prompts.transcript(lines);
        try {
            String summary = llm.complete(LlmPrompt.plain(Prompts.SUMMARY_SYSTEM,
                    Prompts.summaryUser(previous, transcript)));
            if (summary != null && !summary.isBlank()) {
                return truncate(summary.strip(), SUMMARY_MAX_CHARS);
            }
        } catch (RuntimeException e) {
            log.warn("Conversation summary failed, using a digest: {}", e.getMessage());
        }
        String digest = lines.stream()
                .map(m -> (m.role() == MessageRole.AI ? "Interviewer: " : "Candidate: ")
                        + truncate(m.content().replace('\n', ' '), DIGEST_LINE_CHARS))
                .collect(Collectors.joining("\n"));
        String combined = previous == null || previous.isBlank() ? digest : previous + "\n" + digest;
        return combined.length() <= SUMMARY_MAX_CHARS ? combined : combined.substring(combined.length() - SUMMARY_MAX_CHARS);
    }

    private String diffSinceLastAiMessage(UUID sessionId, List<MessageView> all, String currentCode) {
        if (currentCode == null) {
            return null;
        }
        Instant lastAi = null;
        for (int i = all.size() - 1; i >= 0; i--) {
            if (all.get(i).role() == MessageRole.AI) {
                lastAi = all.get(i).createdAt();
                break;
            }
        }
        if (lastAi == null) {
            return null;
        }
        String before = sessions.codeAt(sessionId, lastAi).orElse(null);
        return diffSummary(before, currentCode);
    }

    /** Multiset line diff: cheap, order-insensitive, good enough to tell the interviewer "how much changed". */
    static String diffSummary(String before, String after) {
        if (before == null) {
            return "+" + nonBlankLines(after) + " lines (first code since you last spoke)";
        }
        Map<String, Integer> remaining = new HashMap<>();
        before.lines().map(String::strip).filter(l -> !l.isEmpty()).forEach(l -> remaining.merge(l, 1, Integer::sum));
        int added = 0;
        for (String line : after.lines().map(String::strip).filter(l -> !l.isEmpty()).toList()) {
            Integer count = remaining.get(line);
            if (count == null || count == 0) {
                added++;
            } else {
                remaining.put(line, count - 1);
            }
        }
        int removed = remaining.values().stream().mapToInt(Integer::intValue).sum();
        return added == 0 && removed == 0 ? "no changes" : "+" + added + "/-" + removed + " lines";
    }

    static long nonBlankLines(String code) {
        return code == null ? 0 : code.lines().filter(l -> !l.isBlank()).count();
    }

    static String truncate(String text, int max) {
        if (text == null || text.length() <= max) {
            return text;
        }
        return text.substring(0, max) + "\n[... " + (text.length() - max) + " more characters truncated]";
    }
}
