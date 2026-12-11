package com.interviewprep.worker.judge;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import com.interviewprep.worker.language.LanguageProfile;
import com.interviewprep.worker.sandbox.ProcessResult;
import com.interviewprep.worker.sandbox.RunMeta;
import java.util.Optional;

/**
 * Turns the raw result of one test run into a verdict. Runs in the worker JVM, outside the container, so the
 * candidate's process can't influence the comparison. The rule order is documented in LLD §5.4.
 */
public class Judge {

    private static final int EXIT_KILLED = 137;   // 128 + SIGKILL
    private static final int EXIT_TIMEOUT = 124;  // GNU timeout without KILL

    private final int displayOutputBytes;

    public Judge(int displayOutputBytes) {
        this.displayOutputBytes = displayOutputBytes;
    }

    public TestResultPayload judge(TestCasePayload test, ProcessResult raw, int timeLimitMs, LanguageProfile profile,
            ComparatorType comparator) {
        Optional<RunMeta> meta = RunMeta.parse(raw.stderr());
        String stderr = RunMeta.stripMeta(raw.stderr());
        Long runtimeMs = meta.map(RunMeta::timeMs).orElse(raw.elapsedMs());
        Long memoryKb = meta.map(RunMeta::memoryKb).filter(kb -> kb > 0).orElse(null);
        long effectiveLimit = (long) timeLimitMs + profile.startupAllowanceMs();

        Verdict verdict;
        String message = null;
        if (raw.timedOut()) {
            verdict = Verdict.TIME_LIMIT_EXCEEDED;
            runtimeMs = Math.max(runtimeMs, effectiveLimit);
        } else if (raw.stdoutOverflow()) {
            verdict = Verdict.RUNTIME_ERROR;
            message = "Output limit exceeded";
        } else if (meta.isEmpty()) {
            verdict = Verdict.RUNTIME_ERROR;
            message = "Program was terminated unexpectedly";
        } else {
            RunMeta m = meta.get();
            boolean killed = m.exitCode() == EXIT_KILLED || m.exitCode() == EXIT_TIMEOUT;
            if (killed && m.timeMs() >= effectiveLimit) {
                verdict = Verdict.TIME_LIMIT_EXCEEDED;
            } else if (m.exitCode() == EXIT_KILLED) {
                verdict = Verdict.MEMORY_LIMIT_EXCEEDED;   // SIGKILL before the deadline: the cgroup OOM killer
            } else if (m.exitCode() != 0 && profile.isOutOfMemory(stderr)) {
                verdict = Verdict.MEMORY_LIMIT_EXCEEDED;
            } else if (m.exitCode() != 0) {
                verdict = Verdict.RUNTIME_ERROR;
                message = "Exit code " + m.exitCode();
            } else if (OutputComparator.matches(comparator, test.expectedOutput(), raw.stdout())) {
                verdict = Verdict.ACCEPTED;
            } else {
                verdict = Verdict.WRONG_ANSWER;
            }
        }

        if (test.hidden()) {
            // Hidden tests: verdict and resource usage only. No output, no exception text (it could echo the input).
            return new TestResultPayload(test.testCaseId(), test.orderNo(), true, verdict, runtimeMs, memoryKb,
                    null, null, null);
        }
        return new TestResultPayload(test.testCaseId(), test.orderNo(), false, verdict, runtimeMs, memoryKb,
                truncate(raw.stdout()), truncate(stderr), message);
    }

    public static TestResultPayload skipped(TestCasePayload test) {
        return new TestResultPayload(test.testCaseId(), test.orderNo(), test.hidden(), Verdict.SKIPPED, null, null,
                null, null, "Not run: an earlier test exceeded the time limit");
    }

    String truncate(String text) {
        if (text == null || text.length() <= displayOutputBytes) {
            return text;
        }
        return text.substring(0, displayOutputBytes) + "\n...[truncated]";
    }
}
