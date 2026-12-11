package com.interviewprep.interview.evaluation.service;

import com.interviewprep.interview.interviewer.prompt.Prompts;
import com.interviewprep.interview.problem.service.ProblemModels.InterviewerBrief;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import java.util.List;

/** Prompt for the evaluation draft. The model receives the facts and must not re-judge correctness. */
final class EvaluationPrompts {

    static final String SYSTEM = """
            You are an experienced interviewer at a product company writing the debrief of a live coding interview.
            Be fair, specific and concise. Score each dimension from 1 to 5 (1 = poor, 3 = acceptable, 5 = excellent) \
            with a one-line justification that cites concrete evidence from the transcript or the code.
            Correctness is measured by the test results, which are given to you as facts: do not score it.
            Dimensions:
            - problemUnderstanding: clarifying questions, constraints and edge cases identified before solving.
            - approach: brute force first, then optimisation; reasoning quality; independence from hints.
            - codeQuality: naming, structure, readability, idiomatic use of the language.
            - complexityAnalysis: did they state time/space complexity, and does it match the actual code?
            - communication: did they explain their thinking clearly and respond to questions?
            strengths and improvements: up to 3 short, actionable bullet sentences each.
            summary: 2-3 sentences, addressed to the candidate in the second person.""";

    private static final int MAX_TRANSCRIPT_LINES = 60;
    private static final int MAX_CODE_CHARS = 8000;

    private EvaluationPrompts() {
    }

    static String user(InterviewerBrief problem, EvaluationFacts facts, String approachSummary,
            String conversationSummary, List<MessageView> messages, String finalCode) {
        List<MessageView> tail = messages.size() > MAX_TRANSCRIPT_LINES
                ? messages.subList(messages.size() - MAX_TRANSCRIPT_LINES, messages.size()) : messages;
        String code = finalCode == null ? "(no code)" : finalCode.length() > MAX_CODE_CHARS
                ? finalCode.substring(0, MAX_CODE_CHARS) + "\n[truncated]" : finalCode;
        return """
                PROBLEM: %s (%s)
                Reference approach (for your judgement): %s
                Expected complexity: %s

                FACTS (from the judge and the session; authoritative):
                - Best submission: %d/%d tests passed; accepted: %s; submitted at all: %s
                - Runs: %d, submits: %d, hints used: %d (deepest level %d), time taken: %d min

                APPROACH THE CANDIDATE DESCRIBED BEFORE CODING:
                %s

                %sTRANSCRIPT:
                %s

                FINAL CODE:
                <code>
                %s
                </code>
                """.formatted(problem.title(), problem.difficulty(), problem.referenceApproach(),
                facts.expectedComplexity(), facts.testsPassed(), facts.testsTotal(), facts.accepted(),
                facts.submitted(), facts.runs(), facts.submits(), facts.hintsUsed(), facts.maxHintLevel(),
                facts.timeTakenMin(), approachSummary == null || approachSummary.isBlank() ? "(none)" : approachSummary,
                conversationSummary == null || conversationSummary.isBlank()
                        ? "" : "EARLIER CONVERSATION (summary):\n" + conversationSummary + "\n\n",
                Prompts.transcript(tail), code);
    }
}
