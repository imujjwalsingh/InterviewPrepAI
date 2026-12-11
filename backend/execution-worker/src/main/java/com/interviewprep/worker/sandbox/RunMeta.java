package com.interviewprep.worker.sandbox;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The metadata line sandbox/run.sh appends to stderr after the program exits:
 * {@code __SANDBOX_META__ exit=<code> timeMs=<wall ms> memKb=<peak RSS>}.
 *
 * <p>It is advisory: the program shares a UID with run.sh and could print a fake line. That only lets a candidate
 * misreport their own runtime; hard limits are enforced by the kernel, by {@code timeout} and by the worker deadline,
 * and correctness by comparing stdout in the worker.
 */
public record RunMeta(int exitCode, long timeMs, long memoryKb) {

    public static final String MARKER = "__SANDBOX_META__";
    private static final Pattern LINE =
            Pattern.compile("(?m)^" + MARKER + " exit=(\\d+) timeMs=(\\d+) memKb=(\\d+)\\s*$");

    /** Finds the LAST meta line in stderr. */
    public static Optional<RunMeta> parse(String stderr) {
        if (stderr == null) {
            return Optional.empty();
        }
        Matcher m = LINE.matcher(stderr);
        RunMeta found = null;
        while (m.find()) {
            found = new RunMeta(Integer.parseInt(m.group(1)), Long.parseLong(m.group(2)), Long.parseLong(m.group(3)));
        }
        return Optional.ofNullable(found);
    }

    /** stderr as the candidate should see it: meta lines and the newline run.sh put before them removed. */
    public static String stripMeta(String stderr) {
        if (stderr == null) {
            return "";
        }
        return stderr.replaceAll("\\n?" + MARKER + " [^\\n]*\\n?", "").stripTrailing();
    }
}
