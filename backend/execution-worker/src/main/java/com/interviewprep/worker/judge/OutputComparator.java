package com.interviewprep.worker.judge;

import com.interviewprep.contract.ComparatorType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Compares a program's output with the expected output. All strategies first normalise line endings, strip
 * trailing whitespace on each line and drop trailing blank lines, so "10\n" vs "10" vs "10 \r\n" never decide a verdict.
 */
public final class OutputComparator {

    private static final double EPSILON = 1e-6;

    private OutputComparator() {
    }

    public static boolean matches(ComparatorType type, String expected, String actual) {
        List<String> exp = normalizedLines(expected);
        List<String> act = normalizedLines(actual);
        return switch (type) {
            case EXACT -> exp.equals(act);
            case TOKENS -> tokens(exp).equals(tokens(act));
            case UNORDERED_LINES -> sorted(exp).equals(sorted(act));
            case FLOAT_1E6 -> floatTokensMatch(tokens(exp), tokens(act));
        };
    }

    static List<String> normalizedLines(String text) {
        if (text == null) {
            return List.of();
        }
        List<String> lines = new ArrayList<>();
        for (String line : text.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1)) {
            lines.add(line.stripTrailing());
        }
        while (!lines.isEmpty() && lines.getLast().isEmpty()) {
            lines.removeLast();
        }
        return lines;
    }

    private static List<String> tokens(List<String> lines) {
        List<String> tokens = new ArrayList<>();
        for (String line : lines) {
            for (String token : line.trim().split("\\s+")) {
                if (!token.isEmpty()) {
                    tokens.add(token);
                }
            }
        }
        return tokens;
    }

    private static List<String> sorted(List<String> lines) {
        String[] copy = lines.stream().map(String::strip).toArray(String[]::new);
        Arrays.sort(copy);
        return List.of(copy);
    }

    private static boolean floatTokensMatch(List<String> expected, List<String> actual) {
        if (expected.size() != actual.size()) {
            return false;
        }
        for (int i = 0; i < expected.size(); i++) {
            String e = expected.get(i);
            String a = actual.get(i);
            if (e.equals(a)) {
                continue;
            }
            try {
                double ev = Double.parseDouble(e);
                double av = Double.parseDouble(a);
                if (Double.isNaN(av) || Math.abs(ev - av) > EPSILON * Math.max(1.0, Math.abs(ev))) {
                    return false;
                }
            } catch (NumberFormatException notNumeric) {
                return false;
            }
        }
        return true;
    }
}
