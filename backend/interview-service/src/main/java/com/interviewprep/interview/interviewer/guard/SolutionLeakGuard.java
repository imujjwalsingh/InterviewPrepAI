package com.interviewprep.interview.interviewer.guard;

import java.util.regex.Pattern;

/**
 * Detects interviewer replies that drift into writing code. The interviewer must guide, not solve; the system prompt
 * says so, and this guard enforces it after the fact.
 *
 * <p>Rules: any fenced code block, or at least {@value #CODE_LINE_THRESHOLD} lines that look like statements (ending in
 * ; or { or }, Python block headers like {@code for x in xs:}, or assignments like {@code dp[i] = dp[i-1] + 1}). A
 * single inline identifier such as `HashMap` is fine, and so are numbered plain-English steps (level-3 hints).
 */
public final class SolutionLeakGuard {

    static final int CODE_LINE_THRESHOLD = 3;

    private static final Pattern PY_BLOCK = Pattern.compile("^(def|for|while|if|elif|else|class|try|except|with)\\b.*:$");
    private static final Pattern ASSIGNMENT = Pattern.compile("^[A-Za-z_][\\w\\[\\]\\.]*\\s*(=|\\+=|-=|\\*=)\\s*[^=\\s].*$");
    private static final Pattern NUMBERED_STEP = Pattern.compile("^(\\d+[.)]|[-*•])\\s+[A-Z].*");

    public boolean looksLikeCode(CharSequence text) {
        if (text == null) {
            return false;
        }
        String s = text.toString();
        if (s.contains("```") || s.contains("~~~")) {
            return true;
        }
        int codeLines = 0;
        for (String line : s.split("\\R")) {
            if (isCodeLine(line) && ++codeLines >= CODE_LINE_THRESHOLD) {
                return true;
            }
        }
        return false;
    }

    static boolean isCodeLine(String raw) {
        String line = raw.strip();
        if (line.isEmpty() || NUMBERED_STEP.matcher(line).matches()) {
            return false;
        }
        if (line.endsWith(";") || line.endsWith("{") || line.equals("}") || line.endsWith("};")) {
            return true;
        }
        return PY_BLOCK.matcher(line).matches() || ASSIGNMENT.matcher(line).matches();
    }
}
