package com.interviewprep.worker.judge;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import com.interviewprep.worker.language.JavaProfile;
import com.interviewprep.worker.sandbox.ProcessResult;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JudgeTest {

    private static final int LIMIT = 1000;              // + 400 ms Java start-up allowance = 1400 effective
    private final Judge judge = new Judge(8192);
    private final JavaProfile java = new JavaProfile("img", 384);
    private final TestCasePayload sample = new TestCasePayload(UUID.randomUUID(), 1, "1 2", "3\n", false);
    private final TestCasePayload hidden = new TestCasePayload(UUID.randomUUID(), 5, "secret", "3\n", true);

    @ParameterizedTest(name = "exit={0} time={1} stdout={2} → {3}")
    @CsvSource({
            "0,   120, 3,  ACCEPTED",
            "0,   120, 4,  WRONG_ANSWER",
            "137, 1400, '', TIME_LIMIT_EXCEEDED",
            "137, 300, '',  MEMORY_LIMIT_EXCEEDED",
            "1,   200, '',  RUNTIME_ERROR",
    })
    void mapsRunMetaToVerdict(int exit, long timeMs, String stdout, Verdict expected) {
        assertThat(judge(sample, raw(stdout, meta(exit, timeMs), false, false)).verdict()).isEqualTo(expected);
    }

    @Test
    void javaHeapOverflowIsMemoryLimit() {
        String stderr = "Exception in thread \"main\" java.lang.OutOfMemoryError: Java heap space\n" + meta(1, 300);
        assertThat(judge(sample, raw("", stderr, false, false)).verdict()).isEqualTo(Verdict.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void threadBombIsRuntimeErrorNotMemory() {
        String stderr = "java.lang.OutOfMemoryError: unable to create native thread\n" + meta(1, 300);
        assertThat(judge(sample, raw("", stderr, false, false)).verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
    }

    @Test
    void workerDeadlineIsTimeLimit() {
        assertThat(judge(sample, raw("", "", true, false)).verdict()).isEqualTo(Verdict.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void outputFloodIsRuntimeError() {
        TestResultPayload result = judge(sample, raw("33333", "", false, true));
        assertThat(result.verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
        assertThat(result.message()).isEqualTo("Output limit exceeded");
    }

    @Test
    void missingMetaMeansTheRunnerItselfWasKilled() {
        assertThat(judge(sample, raw("3", "", false, false)).verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
    }

    @Test
    void sampleResultsCarryOutputWithMetaStripped() {
        TestResultPayload result = judge(sample, raw("3\n", "debug line\n" + meta(0, 150), false, false));
        assertThat(result.stdout()).isEqualTo("3\n");
        assertThat(result.stderr()).isEqualTo("debug line");
        assertThat(result.runtimeMs()).isEqualTo(150);
        assertThat(result.memoryKb()).isEqualTo(40000);
    }

    @Test
    void hiddenResultsNeverCarryOutputOrMessages() {
        TestResultPayload result = judge(hidden, raw("secret-derived output", "trace with secret\n" + meta(1, 100),
                false, false));
        assertThat(result.verdict()).isEqualTo(Verdict.RUNTIME_ERROR);
        assertThat(result.stdout()).isNull();
        assertThat(result.stderr()).isNull();
        assertThat(result.message()).isNull();
    }

    @Test
    void theLastMetaLineWins() {
        String stderr = meta(0, 1) + "\n" + meta(137, 1500);
        assertThat(judge(sample, raw("3", stderr, false, false)).verdict()).isEqualTo(Verdict.TIME_LIMIT_EXCEEDED);
    }

    private TestResultPayload judge(TestCasePayload test, ProcessResult raw) {
        return judge.judge(test, raw, LIMIT, java, ComparatorType.EXACT);
    }

    private static ProcessResult raw(String stdout, String stderr, boolean timedOut, boolean overflow) {
        return new ProcessResult(timedOut || overflow ? -1 : 0, stdout, overflow, stderr, false, timedOut, 500);
    }

    private static String meta(int exit, long timeMs) {
        return "\n__SANDBOX_META__ exit=" + exit + " timeMs=" + timeMs + " memKb=40000\n";
    }
}
