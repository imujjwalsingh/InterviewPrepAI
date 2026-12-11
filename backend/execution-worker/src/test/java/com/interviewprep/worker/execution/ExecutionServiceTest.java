package com.interviewprep.worker.execution;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionEventType;
import com.interviewprep.contract.ExecutionPurpose;
import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.Language;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import com.interviewprep.worker.config.WorkerProperties;
import com.interviewprep.worker.judge.Judge;
import com.interviewprep.worker.language.LanguageProfiles;
import com.interviewprep.worker.sandbox.ContainerRuntime;
import com.interviewprep.worker.sandbox.ProcessResult;
import com.interviewprep.worker.sandbox.SandboxException;
import com.interviewprep.worker.sandbox.SandboxSpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class ExecutionServiceTest {

    private final FakeRuntime runtime = new FakeRuntime();
    private final WorkerProperties properties = properties();
    private final ExecutionService service = new ExecutionService(runtime, new LanguageProfiles(properties),
            new Judge(8192), new ExecutionSlots(1), new RecentExecutions(100), properties,
            Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));

    @Test
    void runsSamplesBeforeHiddenTestsAndAlwaysRemovesTheContainer() {
        runtime.program = input -> ok(input.equals("2") ? "4" : "1");  // squares 1 and 2
        ExecutionRequest request = request(
                test(3, "2", "4", true),
                test(1, "1", "1", false),
                test(2, "2", "4", false));
        List<ExecutionEvent> progress = new ArrayList<>();

        ExecutionEvent event = service.execute(request, progress::add).orElseThrow();

        assertThat(progress).extracting(ExecutionEvent::type).containsExactly(ExecutionEventType.RUNNING);
        assertThat(event.overallVerdict()).isEqualTo(Verdict.ACCEPTED);
        assertThat(event.results()).extracting(TestResultPayload::orderNo).containsExactly(1, 2, 3);
        assertThat(runtime.inputs).containsExactly("1", "2", "2");
        assertThat(runtime.removed).containsExactly("sbx-" + request.executionId());
    }

    @Test
    void compilationErrorStopsBeforeAnyTestRuns() {
        runtime.compileResult = new ProcessResult(1, "", false,
                "/sandbox/src/Main.java:3: error: ';' expected\n1 error", false, false, 900);
        ExecutionEvent event = service.execute(request(test(1, "1", "1", false)), e -> { }).orElseThrow();

        assertThat(event.overallVerdict()).isEqualTo(Verdict.COMPILATION_ERROR);
        assertThat(event.compileOutput()).startsWith("Line 3: error: ';' expected");
        assertThat(runtime.inputs).isEmpty();
        assertThat(runtime.removed).hasSize(1);
    }

    @Test
    void afterATimeoutTheRemainingTestsAreSkipped() {
        runtime.program = input -> input.equals("slow")
                ? new ProcessResult(0, "", false, meta(137, 1500), false, false, 1600)
                : ok("1");
        ExecutionEvent event = service.execute(request(
                test(1, "1", "1", false),
                test(2, "slow", "1", true),
                test(3, "1", "1", true)), e -> { }).orElseThrow();

        assertThat(event.results()).extracting(TestResultPayload::verdict)
                .containsExactly(Verdict.ACCEPTED, Verdict.TIME_LIMIT_EXCEEDED, Verdict.SKIPPED);
        assertThat(event.overallVerdict()).isEqualTo(Verdict.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void overallVerdictIsTheFirstFailureInOrder() {
        runtime.program = input -> ok(input.equals("a") ? "x" : "wrong");
        ExecutionEvent event = service.execute(request(
                test(1, "a", "x", false),
                test(2, "b", "x", true)), e -> { }).orElseThrow();
        assertThat(event.overallVerdict()).isEqualTo(Verdict.WRONG_ANSWER);
    }

    @Test
    void infrastructureFailureBecomesInternalErrorInsteadOfThrowing() {
        runtime.failStart = true;
        ExecutionEvent event = service.execute(request(test(1, "1", "1", false)), e -> { }).orElseThrow();
        assertThat(event.overallVerdict()).isEqualTo(Verdict.INTERNAL_ERROR);
    }

    @Test
    void duplicateDeliveryOnTheSameInstanceIsSkipped() {
        runtime.program = input -> ok("1");
        ExecutionRequest request = request(test(1, "1", "1", false));
        assertThat(service.execute(request, e -> { })).isPresent();
        assertThat(service.execute(request, e -> { })).isEmpty();
    }

    @Test
    void containerTtlCoversAllTestsButIsCapped() {
        ExecutionRequest small = request(test(1, "1", "1", false));
        SandboxSpec spec = service.spec(small, new LanguageProfiles(properties).of(Language.JAVA), small.testCases());
        assertThat(spec.ttlSeconds()).isEqualTo(20 + 4);  // (1000 + 400 + 2000) ms → 4 s per test
        assertThat(spec.memoryMb()).isEqualTo(512);
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private static ExecutionRequest request(TestCasePayload... tests) {
        return new ExecutionRequest(UUID.randomUUID(), ExecutionPurpose.SUBMIT, UUID.randomUUID(), UUID.randomUUID(),
                Language.JAVA, "public class Main {}", 1000, 256, ComparatorType.EXACT, List.of(tests), Instant.now());
    }

    private static TestCasePayload test(int order, String input, String expected, boolean hidden) {
        return new TestCasePayload(UUID.randomUUID(), order, input, expected, hidden);
    }

    private static ProcessResult ok(String stdout) {
        return new ProcessResult(0, stdout, false, meta(0, 100), false, false, 150);
    }

    private static String meta(int exit, long timeMs) {
        return "\n__SANDBOX_META__ exit=" + exit + " timeMs=" + timeMs + " memKb=30000\n";
    }

    static WorkerProperties properties() {
        return new WorkerProperties("test-worker", 1, "docker",
                new WorkerProperties.Images("interviewprep/sandbox-java:21", "interviewprep/sandbox-python:3.12"),
                new WorkerProperties.Sandbox(64, 1.0, 64, 16, 384, 33_554_432L, Duration.ofSeconds(300)),
                new WorkerProperties.Limits(Duration.ofSeconds(30), Duration.ofSeconds(10), Duration.ofSeconds(25),
                        Duration.ofSeconds(2), 65_536, 4_194_304, 65_536, 8192, 1));
    }

    /** Pretends to be Docker: upload and compile succeed unless told otherwise; tests run {@link #program}. */
    static final class FakeRuntime implements ContainerRuntime {
        Function<String, ProcessResult> program = input -> ok("");
        ProcessResult compileResult = new ProcessResult(0, "", false, "", false, false, 800);
        boolean failStart;
        final List<String> inputs = new ArrayList<>();
        final List<String> removed = new ArrayList<>();

        @Override
        public String start(SandboxSpec spec) {
            if (failStart) {
                throw new SandboxException("docker daemon not reachable");
            }
            return spec.name();
        }

        @Override
        public ProcessResult exec(String container, List<String> command, byte[] stdin, Duration timeout,
                int stdoutCap, boolean killOnStdoutOverflow, int stderrCap) {
            if (command.getFirst().equals("sh")) {
                return new ProcessResult(0, "", false, "", false, false, 50);
            }
            if (command.contains("javac")) {
                return compileResult;
            }
            String input = new String(stdin, StandardCharsets.UTF_8);
            inputs.add(input);
            return program.apply(input);
        }

        @Override
        public void remove(String container) {
            removed.add(container);
        }
    }
}
