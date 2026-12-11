package com.interviewprep.interview.interviewer.llm;

import com.interviewprep.contract.Verdict;
import com.interviewprep.interview.interviewer.prompt.ActionInput;
import com.interviewprep.interview.interviewer.prompt.InterviewContext;
import com.interviewprep.interview.interviewer.prompt.InterviewerAction;
import com.interviewprep.interview.session.domain.Phase;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Deterministic interviewer for running without an API key (and the fallback when the LLM fails mid-interview).
 * It follows the same phase script a human interviewer would: clarify → brute force → optimise → code → dry run →
 * complexity → follow-up. Streaming is simulated word by word so the UI behaves the same as with a real model.
 */
public class ScriptedInterviewerLlm implements InterviewerLlm {

    public static final String NAME = "scripted";
    private static final long CHUNK_DELAY_MS = 12;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String stream(LlmPrompt prompt, Predicate<String> sink) {
        String text = complete(prompt);
        StringBuilder accepted = new StringBuilder();
        for (String chunk : text.split("(?<= )")) {
            if (!sink.test(chunk)) {
                break;
            }
            accepted.append(chunk);
            pause();
        }
        return accepted.toString();
    }

    @Override
    public String complete(LlmPrompt prompt) {
        return prompt.action() == null ? "" : render(prompt.action(), prompt.context(), prompt.input());
    }

    @Override
    public <T> Optional<T> structured(LlmPrompt prompt, Class<T> type) {
        return Optional.empty();
    }

    public String render(InterviewerAction action, InterviewContext ctx, ActionInput in) {
        String title = ctx == null ? "this problem" : "**" + ctx.problem().title() + "**";
        return switch (action) {
            case INTRO -> "Hi! I'm Alex, and I'll be your interviewer today. We'll be working on " + title
                    + ". Take a moment to read the statement and the constraints. Do you have any clarifying "
                    + "questions before we talk about an approach?";
            case ANSWER -> answer(ctx, in);
            case ASK_APPROACH -> "Great. How would you approach this? Feel free to start with a brute-force idea "
                    + "and its time complexity, and then we can refine it.";
            case START_CODING -> "Sounds like a plan. Go ahead and code it up, and keep thinking out loud. You can "
                    + "Run against the sample tests at any time.";
            case START_REVIEW -> "Alright, let's review it. Walk me through your code on a small edge case, for "
                    + "example the smallest valid input.";
            case ACCEPTED -> "Nice work, every test passes, including the hidden ones! Let's review it: walk me "
                    + "through your code on a small edge case, such as the smallest valid input.";
            case HINT -> "Here's a hint: " + in.hintText();
            case TIME_CHECK -> "Quick time check: about " + in.count() + " minutes left. How are you doing? If "
                    + "you're not done yet, focus on getting a working solution first.";
            case IDLE_NUDGE -> "How's it going? What are you thinking about right now? If a specific part is "
                    + "blocking you, tell me which one.";
            case FAILURE_STREAK -> failureHelp(in.verdict());
            case WRONG_DIRECTION -> "Before you go further: what's the time complexity of what you're writing, and "
                    + "does it fit the constraints?";
            case WRAP_UP -> "Thanks for your time today, that's the end of our interview. I'm putting together "
                    + "your evaluation report now.";
        };
    }

    private static String answer(InterviewContext ctx, ActionInput in) {
        if (ctx == null) {
            return "Got it. Go on.";
        }
        String said = in.userMessage() == null ? "" : in.userMessage().toLowerCase(Locale.ROOT);
        Phase phase = ctx.phase();
        long spoken = ctx.aiMessagesIn(phase);
        return switch (phase) {
            case INTRO -> said.contains("?")
                    ? "Good question. Everything you need is in the statement and the constraints: assume the input "
                    + "is always valid and within those limits. Anything else, or shall we discuss your approach?"
                    : "Sounds good. When you're ready, click \"Discuss approach\" and tell me how you'd solve it.";
            case APPROACH -> pick(List.of(
                    "That's a reasonable start. What would the brute-force version look like, and what's its time "
                            + "complexity?",
                    "Good. Can you do better than that? Which part of the brute force repeats work?",
                    "What edge cases do you need to handle? Once you're comfortable with the plan, click \"Start "
                            + "coding\"."), spoken);
            case CODING -> said.contains("?")
                    ? "Good question: think about how your code behaves on the constraints' extremes. What would you "
                    + "expect for the smallest valid input?"
                    : "Thanks for talking me through it. Keep going, and Run the samples whenever you're ready.";
            case REVIEW -> pick(List.of(
                    "Thanks. What are the time and space complexity of your solution?",
                    "Good. A follow-up: " + firstFollowUp(ctx),
                    "Great discussion. That covers everything I wanted to ask. You can end the interview whenever "
                            + "you're ready."), Math.max(0, spoken - 1));
            default -> "Thanks!";
        };
    }

    private static String failureHelp(Verdict verdict) {
        if (verdict == null) {
            return "Let's debug together. Which input would you trace by hand first?";
        }
        return switch (verdict) {
            case COMPILATION_ERROR -> "A few compile errors in a row: read the first one carefully. Which line does it "
                    + "point at, and what does the compiler expect there?";
            case TIME_LIMIT_EXCEEDED -> "It keeps timing out. What's the complexity of your loops for the largest "
                    + "input in the constraints?";
            case MEMORY_LIMIT_EXCEEDED -> "It keeps running out of memory. Which data structure in your code grows "
                    + "with the input, and how big can it get?";
            case RUNTIME_ERROR -> "It keeps crashing. What could throw on that input: an index out of range, a "
                    + "null, a division by zero?";
            default -> "The output still doesn't match. Trace the failing sample by hand: where does your output "
                    + "first diverge from the expected one?";
        };
    }

    private static String firstFollowUp(InterviewContext ctx) {
        List<String> followUps = ctx.problem().followUps();
        return followUps == null || followUps.isEmpty()
                ? "how would your solution change if the input didn't fit in memory?"
                : followUps.getFirst();
    }

    private static String pick(List<String> script, long index) {
        return script.get((int) Math.min(index, script.size() - 1));
    }

    private static void pause() {
        try {
            Thread.sleep(CHUNK_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
