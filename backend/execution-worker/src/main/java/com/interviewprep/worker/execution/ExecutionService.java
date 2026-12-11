package com.interviewprep.worker.execution;

import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import com.interviewprep.worker.config.WorkerProperties;
import com.interviewprep.worker.judge.Judge;
import com.interviewprep.worker.language.LanguageProfile;
import com.interviewprep.worker.language.LanguageProfile.SourceFile;
import com.interviewprep.worker.language.LanguageProfiles;
import com.interviewprep.worker.sandbox.ContainerRuntime;
import com.interviewprep.worker.sandbox.ProcessResult;
import com.interviewprep.worker.sandbox.SandboxSpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs one execution request end to end: one container per submission, compile once, then one {@code docker exec}
 * per test (samples first), judge each, and always remove the container.
 *
 * <p>Never throws for anything the candidate's code does: every outcome is a verdict. Infrastructure failures
 * (Docker down, image missing) become INTERNAL_ERROR so the user gets an answer instead of waiting for the sweeper.
 */
public class ExecutionService {

    private static final Logger log = LoggerFactory.getLogger(ExecutionService.class);
    private static final String RUN_SCRIPT = "/opt/sandbox/run.sh";
    private static final long BASE_TTL_SECONDS = 20;

    private final ContainerRuntime runtime;
    private final LanguageProfiles profiles;
    private final Judge judge;
    private final ExecutionSlots slots;
    private final RecentExecutions recent;
    private final WorkerProperties properties;
    private final Clock clock;

    public ExecutionService(ContainerRuntime runtime, LanguageProfiles profiles, Judge judge, ExecutionSlots slots,
            RecentExecutions recent, WorkerProperties properties, Clock clock) {
        this.runtime = runtime;
        this.profiles = profiles;
        this.judge = judge;
        this.slots = slots;
        this.recent = recent;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * @param progress receives the RUNNING event once a slot is acquired
     * @return the COMPLETED event, or empty if this instance already handled this execution id (duplicate delivery)
     */
    public Optional<ExecutionEvent> execute(ExecutionRequest request, Consumer<ExecutionEvent> progress) {
        if (!recent.markIfNew(request.executionId())) {
            log.info("Skipping duplicate execution {}", request.executionId());
            return Optional.empty();
        }
        slots.acquire();
        long started = System.nanoTime();
        try {
            progress.accept(ExecutionEvent.running(request, properties.id(), clock.instant()));
            ExecutionEvent result = run(request);
            log.info("Execution {} ({} {}, {} tests) → {} in {} ms", request.executionId(), request.purpose(),
                    request.language(), request.testCases().size(), result.overallVerdict(),
                    (System.nanoTime() - started) / 1_000_000);
            return Optional.of(result);
        } catch (RuntimeException e) {
            log.error("Execution {} failed with an infrastructure error", request.executionId(), e);
            recent.forget(request.executionId()); // allow a redelivery to try again
            return Optional.of(ExecutionEvent.completed(request, Verdict.INTERNAL_ERROR,
                    "The code runner is temporarily unavailable. Please try again.", List.of(), properties.id(),
                    clock.instant()));
        } finally {
            slots.release();
        }
    }

    private ExecutionEvent run(ExecutionRequest request) {
        LanguageProfile profile = profiles.of(request.language());
        SourceFile source = profile.sourceFile(request.sourceCode());
        // Samples first: once a hidden test has run, no output is ever shown again, so there is no channel left to
        // exfiltrate hidden input through.
        List<TestCasePayload> tests = request.testCases().stream()
                .sorted(Comparator.comparing(TestCasePayload::hidden).thenComparingInt(TestCasePayload::orderNo))
                .toList();
        if (tests.isEmpty()) {
            return completed(request, Verdict.INTERNAL_ERROR, "No test cases in request", List.of());
        }

        String container = runtime.start(spec(request, profile, tests));
        try {
            upload(container, source, request.sourceCode());
            Optional<String> compileError = compile(container, profile, source);
            if (compileError.isPresent()) {
                return completed(request, Verdict.COMPILATION_ERROR, compileError.get(), List.of());
            }
            List<TestResultPayload> results = runTests(container, request, profile, source, tests);
            Verdict overall = results.stream()
                    .map(TestResultPayload::verdict)
                    .filter(v -> v != Verdict.ACCEPTED && v != Verdict.SKIPPED)
                    .findFirst()
                    .orElse(Verdict.ACCEPTED);
            return completed(request, overall, null, results);
        } finally {
            runtime.remove(container);
        }
    }

    private void upload(String container, SourceFile source, String code) {
        // The file name was validated as an identifier + extension, and is passed as $1, never spliced into the script.
        List<String> command = List.of("sh", "-c", "mkdir -p /sandbox/src /sandbox/out && cat > /sandbox/src/$1",
                "sh", source.fileName());
        ProcessResult result = runtime.exec(container, command, code.getBytes(StandardCharsets.UTF_8),
                properties.limits().uploadTimeout(), 4096, false, 4096);
        if (!result.succeeded()) {
            throw new IllegalStateException("Uploading source failed: " + result.stderr());
        }
    }

    private Optional<String> compile(String container, LanguageProfile profile, SourceFile source) {
        Optional<List<String>> command = profile.compileCommand(source);
        if (command.isEmpty()) {
            return Optional.empty();
        }
        ProcessResult result = runtime.exec(container, command.get(), null, properties.limits().compileTimeout(),
                properties.limits().stderrCaptureBytes(), false, properties.limits().stderrCaptureBytes());
        if (result.succeeded()) {
            return Optional.empty();
        }
        if (result.timedOut() || result.exitCode() == 137) {
            return Optional.of("Compilation timed out");
        }
        // javac reports to stderr, py_compile too; some tools use stdout.
        String output = (result.stderr() + "\n" + result.stdout()).strip();
        return Optional.of(profile.cleanCompilerOutput(output, source));
    }

    private List<TestResultPayload> runTests(String container, ExecutionRequest request, LanguageProfile profile,
            SourceFile source, List<TestCasePayload> tests) {
        WorkerProperties.Limits limits = properties.limits();
        int effectiveLimitMs = request.timeLimitMs() + profile.startupAllowanceMs();
        Duration deadline = Duration.ofMillis(effectiveLimitMs).plus(limits.execGrace());
        List<String> command = new ArrayList<>();
        command.add(RUN_SCRIPT);
        command.add(String.valueOf(effectiveLimitMs));
        command.addAll(profile.runCommand(source, request.memoryLimitMb()));

        List<TestResultPayload> results = new ArrayList<>(tests.size());
        int timeouts = 0;
        for (TestCasePayload test : tests) {
            if (timeouts >= limits.stopAfterTimeouts()) {
                results.add(Judge.skipped(test));
                continue;
            }
            byte[] input = test.input() == null ? new byte[0] : test.input().getBytes(StandardCharsets.UTF_8);
            ProcessResult raw = runtime.exec(container, command, input, deadline, stdoutCap(test), true,
                    limits.stderrCaptureBytes());
            TestResultPayload result = judge.judge(test, raw, request.timeLimitMs(), profile, request.comparator());
            if (result.verdict() == Verdict.TIME_LIMIT_EXCEEDED) {
                timeouts++;
            }
            results.add(result);
        }
        return results;
    }

    /** Enough room for a correct answer twice over, but never unbounded. */
    int stdoutCap(TestCasePayload test) {
        WorkerProperties.Limits limits = properties.limits();
        long expected = test.expectedOutput() == null ? 0 : test.expectedOutput().length();
        long cap = Math.max(limits.stdoutMinCaptureBytes(), expected * 2 + 1024);
        return (int) Math.min(cap, limits.stdoutMaxCaptureBytes());
    }

    SandboxSpec spec(ExecutionRequest request, LanguageProfile profile, List<TestCasePayload> tests) {
        WorkerProperties.Sandbox sandbox = properties.sandbox();
        long perTestSeconds = (request.timeLimitMs() + profile.startupAllowanceMs()
                + properties.limits().execGrace().toMillis()) / 1000 + 1;
        long ttl = Math.min(BASE_TTL_SECONDS + perTestSeconds * tests.size(), sandbox.maxContainerTtl().toSeconds());
        return new SandboxSpec(
                "sbx-" + request.executionId(),
                profile.image(),
                profile.containerMemoryMb(request.memoryLimitMb()),
                sandbox.cpus(),
                sandbox.pidsLimit(),
                sandbox.workdirTmpfsMb(),
                sandbox.tmpTmpfsMb(),
                sandbox.maxFileSizeBytes(),
                ttl,
                clock.instant().getEpochSecond() + ttl);
    }

    private ExecutionEvent completed(ExecutionRequest request, Verdict verdict, String compileOutput,
            List<TestResultPayload> results) {
        return ExecutionEvent.completed(request, verdict, compileOutput, results, properties.id(), clock.instant());
    }
}
