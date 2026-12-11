package com.interviewprep.interview.evaluation.service;

import com.interviewprep.interview.evaluation.service.EvaluationDraft.ScoreItem;
import com.interviewprep.interview.session.domain.MessageRole;
import com.interviewprep.interview.session.domain.Phase;
import com.interviewprep.interview.session.service.SessionModels.MessageView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Offline stand-in for the LLM's part of the evaluation (no API key, or the LLM failed). Simple, explainable signals
 * from the transcript and the final code. Deliberately conservative: it never awards 5s.
 */
public final class HeuristicEvaluator {

    private static final Pattern BIG_O = Pattern.compile("(?i)\\bO\\s*\\(");
    private static final Pattern EDGE_WORDS = Pattern.compile(
            "(?i)\\b(empty|negative|duplicate|overflow|zero|null|edge|constraint|large|sorted|single|limit)s?\\b");
    private static final Pattern METHOD = Pattern.compile(
            "(?m)^\\s*(?:(?:public|private|protected|static|final)\\s+)+[\\w<>\\[\\], ]+\\s+\\w+\\s*\\(|^\\s*def\\s+\\w+\\s*\\(");

    private HeuristicEvaluator() {
    }

    public static EvaluationDraft evaluate(List<MessageView> messages, String approachSummary, String finalCode,
            EvaluationFacts facts) {
        List<String> intro = userText(messages, Phase.INTRO);
        List<String> review = userText(messages, Phase.REVIEW);
        String everything = String.join(" ", userText(messages, null));

        int understanding = intro.isEmpty() ? 2 : intro.size() == 1 ? 3 : 4;
        boolean edgeAware = EDGE_WORDS.matcher(String.join(" ", intro) + " " + approachSummaryOrEmpty(approachSummary))
                .find();
        if (edgeAware && understanding < 4) {
            understanding++;
        }

        String approachText = approachSummaryOrEmpty(approachSummary);
        int approach = approachText.isBlank() ? 2 : approachText.length() < 80 ? 3 : 4;
        if (BIG_O.matcher(approachText).find() && approach < 4) {
            approach++;
        }

        int methods = finalCode == null ? 0 : (int) METHOD.matcher(finalCode).results().count();
        int codeQuality = finalCode == null || finalCode.isBlank() ? 1 : methods >= 2 ? 4 : 3;

        String reviewText = String.join(" ", review).toLowerCase(Locale.ROOT);
        int complexity = BIG_O.matcher(reviewText).find() ? (reviewText.contains("space") ? 4 : 3)
                : BIG_O.matcher(everything).find() ? 3 : 2;

        int words = everything.isBlank() ? 0 : everything.trim().split("\\s+").length;
        int communication = words < 30 ? 2 : words < 150 ? 3 : 4;

        List<String> strengths = new ArrayList<>();
        List<String> improvements = new ArrayList<>();
        if (facts.accepted()) {
            strengths.add("Reached a solution that passed every test, including the hidden ones.");
        }
        if (understanding >= 4) {
            strengths.add("Asked clarifying questions before solving.");
        }
        if (approach >= 4) {
            strengths.add("Explained the approach before coding.");
        }
        if (facts.hintsUsed() == 0 && facts.accepted()) {
            strengths.add("Solved it without hints.");
        }
        if (complexity <= 2) {
            improvements.add("State the time and space complexity of your solution explicitly.");
        }
        if (understanding <= 2) {
            improvements.add("Ask about constraints and edge cases before you start solving.");
        }
        if (!facts.samplesPassedOnRun() && !facts.accepted()) {
            improvements.add("Get a working brute-force solution first, then optimise.");
        }
        if (facts.submitted() && !facts.accepted()) {
            improvements.add("Test edge cases yourself before submitting.");
        }
        if (communication <= 2) {
            improvements.add("Think out loud more: explain what you are doing and why.");
        }
        if (facts.maxHintLevel() >= 2) {
            improvements.add("Practise this topic so you can make progress with fewer hints.");
        }
        if (strengths.isEmpty()) {
            strengths.add("Stayed engaged with the problem through the session.");
        }

        return new EvaluationDraft(
                new ScoreItem(understanding, intro.isEmpty()
                        ? "Moved on without asking any clarifying questions."
                        : "Asked " + intro.size() + " question(s) while clarifying the problem."
                                + (edgeAware ? " Mentioned edge cases or constraints." : "")),
                new ScoreItem(approach, approachText.isBlank()
                        ? "Did not describe an approach before coding."
                        : "Described an approach before coding" + (BIG_O.matcher(approachText).find()
                                ? ", including its complexity." : ", without stating its complexity.")),
                new ScoreItem(codeQuality, finalCode == null || finalCode.isBlank()
                        ? "No code was written."
                        : methods >= 2 ? "Code is split into methods." : "Code works in a single block; consider "
                                + "extracting helpers."),
                new ScoreItem(complexity, complexity >= 3
                        ? "Discussed complexity using Big-O notation."
                        : "Did not analyse time or space complexity."),
                new ScoreItem(communication, "Wrote about " + words + " words to the interviewer."),
                strengths.stream().limit(3).toList(),
                improvements.stream().limit(3).toList(),
                "Generated by the offline evaluator (no LLM configured). Correctness comes from the judge; the other "
                        + "scores are based on simple transcript and code signals.");
    }

    private static List<String> userText(List<MessageView> messages, Phase phase) {
        return messages.stream()
                .filter(m -> m.role() == MessageRole.USER && (phase == null || m.phase() == phase))
                .map(MessageView::content)
                .toList();
    }

    private static String approachSummaryOrEmpty(String s) {
        return s == null ? "" : s;
    }
}
