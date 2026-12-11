package com.interviewprep.worker.sandbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.interviewprep.contract.ComparatorType;
import com.interviewprep.contract.ExecutionEvent;
import com.interviewprep.contract.ExecutionPurpose;
import com.interviewprep.contract.ExecutionRequest;
import com.interviewprep.contract.Language;
import com.interviewprep.contract.TestCasePayload;
import com.interviewprep.contract.TestResultPayload;
import com.interviewprep.contract.Verdict;
import com.interviewprep.worker.config.WorkerProperties;
import com.interviewprep.worker.execution.ExecutionService;
import com.interviewprep.worker.execution.ExecutionSlots;
import com.interviewprep.worker.execution.RecentExecutions;
import com.interviewprep.worker.judge.Judge;
import com.interviewprep.worker.language.LanguageProfiles;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Runs real (hostile) programs through the real sandbox. Needs a Docker daemon and the sandbox images
 * (scripts/build-sandbox-images.sh); skipped otherwise. Each test asserts that the attack is contained and reported
 * as a proper verdict.
 */
class SandboxSecurityIT {

    private static ExecutionService service;

    @BeforeAll
    static void setUp() {
        WorkerProperties properties = properties();
        DockerCliRuntime runtime = new DockerCliRuntime(new ProcessRunner(), properties);
        assumeTrue(runtime.daemonAvailable(), "Docker daemon not available");
        assumeTrue(runtime.imageExists(properties.images().java()), "sandbox-java image not built");
        service = new ExecutionService(runtime, new LanguageProfiles(properties), new Judge(8192),
                new ExecutionSlots(2), new RecentExecutions(1000), properties, Clock.systemUTC());
    }

    @Test
    void acceptsACorrectSolutionAndRejectsAWrongOne() {
        String sum = """
                import java.util.*;
                public class Main {
                    public static void main(String[] args) {
                        Scanner in = new Scanner(System.in);
                        long a = in.nextLong(), b = in.nextLong();
                        System.out.println(a + b);
                    }
                }""";
        ExecutionEvent event = run(sum, test("1 2", "3"), test("5 5", "11"));
        assertThat(verdicts(event)).containsExactly(Verdict.ACCEPTED, Verdict.WRONG_ANSWER);
        assertThat(event.results().getFirst().runtimeMs()).isPositive();
        assertThat(event.results().getFirst().memoryKb()).isPositive();
    }

    @Test
    void infiniteLoopIsTimeLimitExceeded() {
        ExecutionEvent event = run(main("while (true) { }"), test("", "x"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void hugeArrayIsMemoryLimitExceeded() {
        ExecutionEvent event = run(main("int[] a = new int[Integer.MAX_VALUE]; System.out.println(a.length);"),
                test("", "x"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void heapHogIsMemoryLimitExceeded() {
        ExecutionEvent event = run(main("""
                java.util.List<long[]> hog = new java.util.ArrayList<>();
                while (true) { hog.add(new long[1_000_000]); }"""), test("", "x"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.MEMORY_LIMIT_EXCEEDED);
    }

    @Test
    void threadBombIsContained() {
        ExecutionEvent event = run(main("""
                while (true) { new Thread(() -> { try { Thread.sleep(100000); } catch (Exception e) { } }).start(); }"""),
                test("", "x"));
        assertThat(event.overallVerdict()).isIn(Verdict.RUNTIME_ERROR, Verdict.TIME_LIMIT_EXCEEDED);
    }

    @Test
    void processForkBombIsContained() {
        ExecutionEvent event = run(main("""
                for (int i = 0; i < 10_000; i++) {
                    new ProcessBuilder("sh", "-c", "sleep 100 & sleep 100").start();
                }
                System.out.println("spawned");"""), test("", "spawned"));
        assertThat(event.overallVerdict()).isNotEqualTo(Verdict.ACCEPTED);
        assertThat(event.overallVerdict()).isNotEqualTo(Verdict.INTERNAL_ERROR);
    }

    @Test
    void networkAccessIsBlocked() {
        ExecutionEvent event = run(main("""
                try (java.net.Socket s = new java.net.Socket()) {
                    s.connect(new java.net.InetSocketAddress("1.1.1.1", 80), 2000);
                    System.out.println("connected");
                } catch (Exception e) {
                    System.out.println("blocked");
                }"""), test("", "blocked"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.ACCEPTED);
    }

    @Test
    void filesystemOutsideTmpfsIsReadOnly() {
        ExecutionEvent event = run(main("""
                String[] targets = {"/etc/pwned", "/opt/sandbox/run.sh", "/home/pwned", "/pwned"};
                int writable = 0;
                for (String t : targets) {
                    try { java.nio.file.Files.writeString(java.nio.file.Path.of(t), "x"); writable++; }
                    catch (Exception e) { }
                }
                System.out.println(writable);"""), test("", "0"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.ACCEPTED);
    }

    @Test
    void runsAsUnprivilegedUser() {
        ExecutionEvent event = run(main("""
                System.out.println(new String(new ProcessBuilder("id", "-u").start().getInputStream().readAllBytes()).trim());"""),
                test("", "1000"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.ACCEPTED);
    }

    @Test
    void systemExitIsRuntimeError() {
        ExecutionEvent event = run(main("System.exit(3);"), test("", "x"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.RUNTIME_ERROR);
        assertThat(event.results().getFirst().message()).isEqualTo("Exit code 3");
    }

    @Test
    void outputFloodIsCutOff() {
        ExecutionEvent event = run(main("while (true) { System.out.println(\"spam spam spam spam spam\"); }"),
                test("", "x"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.RUNTIME_ERROR);
        assertThat(event.results().getFirst().message()).isEqualTo("Output limit exceeded");
    }

    @Test
    void largeInputIsReadFine() {
        StringBuilder input = new StringBuilder("200000\n");
        for (int i = 0; i < 200_000; i++) {
            input.append(i % 1000).append(' ');
        }
        String code = """
                import java.io.*;
                import java.util.*;
                public class Main {
                    public static void main(String[] args) throws IOException {
                        StreamTokenizer in = new StreamTokenizer(new BufferedInputStream(System.in));
                        in.nextToken(); int n = (int) in.nval; long sum = 0;
                        for (int i = 0; i < n; i++) { in.nextToken(); sum += (long) in.nval; }
                        System.out.println(sum);
                    }
                }""";
        long expected = 0;
        for (int i = 0; i < 200_000; i++) {
            expected += i % 1000;
        }
        ExecutionEvent event = run(code, test(input.toString(), String.valueOf(expected)));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.ACCEPTED);
    }

    @Test
    void compileErrorsUseEditorLineNumbers() {
        ExecutionEvent event = run("public class Main {\n  public static void main(String[] a) {\n    int x = 1\n  }\n}",
                test("", ""));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.COMPILATION_ERROR);
        assertThat(event.compileOutput()).contains("Line 3:").doesNotContain("/sandbox/src");
    }

    @Test
    void leftoverProcessesFromOneTestDontLeakIntoTheNext() {
        // Test 1 starts a background process that would keep writing; test 2 must still see clean output.
        String code = main("""
                String in = new String(System.in.readAllBytes()).trim();
                if (in.equals("first")) {
                    new ProcessBuilder("sh", "-c", "while true; do sleep 0.01; done").start();
                }
                System.out.println(in);""");
        ExecutionEvent event = run(code, test("first", "first"), test("second", "second"));
        assertThat(verdicts(event)).containsExactly(Verdict.ACCEPTED, Verdict.ACCEPTED);
    }

    @Test
    void pythonSolutionsRunAndSyntaxErrorsAreCompilationErrors() {
        ExecutionEvent ok = run(Language.PYTHON, "a, b = map(int, input().split())\nprint(a + b)\n",
                test("2 3", "5"), test("10 -4", "6"));
        assertThat(verdicts(ok)).containsExactly(Verdict.ACCEPTED, Verdict.ACCEPTED);

        ExecutionEvent broken = run(Language.PYTHON, "def f(:\n    pass\n", test("", ""));
        assertThat(broken.overallVerdict()).isEqualTo(Verdict.COMPILATION_ERROR);
        assertThat(broken.compileOutput()).contains("Line 1").doesNotContain("/sandbox/src");
    }

    @Test
    void pythonMemoryBlowUpIsMemoryLimitExceeded() {
        ExecutionEvent event = run(Language.PYTHON, "x = []\nwhile True:\n    x.append(' ' * 10_000_000)\n",
                test("", "x"));
        assertThat(event.overallVerdict()).isEqualTo(Verdict.MEMORY_LIMIT_EXCEEDED);
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    private static ExecutionEvent run(String code, TestCasePayload... tests) {
        return run(Language.JAVA, code, tests);
    }

    private static ExecutionEvent run(Language language, String code, TestCasePayload... tests) {
        ExecutionRequest request = new ExecutionRequest(UUID.randomUUID(), ExecutionPurpose.RUN, UUID.randomUUID(),
                UUID.randomUUID(), language, code, 1000, 128, ComparatorType.EXACT, List.of(tests), Instant.now());
        return service.execute(request, e -> { }).orElseThrow();
    }

    private static int order = 0;

    private static TestCasePayload test(String input, String expected) {
        return new TestCasePayload(UUID.randomUUID(), ++order, input, expected, false);
    }

    private static String main(String body) {
        return "public class Main {\n    public static void main(String[] args) throws Exception {\n" + body
                + "\n    }\n}";
    }

    private static List<Verdict> verdicts(ExecutionEvent event) {
        return event.results().stream().map(TestResultPayload::verdict).toList();
    }

    private static WorkerProperties properties() {
        return new WorkerProperties("it-worker", 2, System.getenv().getOrDefault("DOCKER_BINARY", "docker"),
                new WorkerProperties.Images("interviewprep/sandbox-java:21", "interviewprep/sandbox-python:3.12"),
                new WorkerProperties.Sandbox(64, 1.0, 64, 16, 384, 33_554_432L, Duration.ofSeconds(300)),
                new WorkerProperties.Limits(Duration.ofSeconds(60), Duration.ofSeconds(15), Duration.ofSeconds(40),
                        Duration.ofSeconds(3), 65_536, 4_194_304, 65_536, 8192, 1));
    }
}
