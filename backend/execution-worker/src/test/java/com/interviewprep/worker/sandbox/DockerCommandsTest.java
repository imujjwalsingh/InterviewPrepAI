package com.interviewprep.worker.sandbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Guards the sandbox's security posture: if a flag is removed or weakened, this fails. */
class DockerCommandsTest {

    private static final SandboxSpec SPEC = new SandboxSpec("sbx-123", "interviewprep/sandbox-java:21", 512, 1.0, 64,
            64, 16, 33_554_432L, 120, 1_900_000_000L);

    private final List<String> run = DockerCommands.run("docker", SPEC);

    @Test
    void isolatesNetworkFilesystemAndPrivileges() {
        assertThat(pairs()).contains(
                "--network none",
                "--user 1000:1000",
                "--cap-drop ALL",
                "--security-opt no-new-privileges",
                "--log-driver none");
        assertThat(run).contains("--read-only", "--rm");
        assertThat(run).noneMatch(arg -> arg.startsWith("--privileged") || arg.equals("-v") || arg.equals("--volume")
                || arg.startsWith("--mount") || arg.startsWith("--cap-add"));
    }

    @Test
    void appliesResourceLimitsWithoutSwap() {
        assertThat(pairs()).contains("--memory 512m", "--memory-swap 512m", "--cpus 1.00", "--pids-limit 64",
                "--ulimit nofile=256:256", "--ulimit fsize=33554432:33554432", "--ulimit core=0");
    }

    @Test
    void onlyTmpfsIsWritableAndNothingIsExecutableThere() {
        assertThat(pairs()).contains(
                "--tmpfs /sandbox:rw,nosuid,nodev,noexec,size=64m,uid=1000,gid=1000,mode=0700",
                "--tmpfs /tmp:rw,nosuid,nodev,noexec,size=16m,uid=1000,gid=1000,mode=1777");
    }

    @Test
    void containerSelfDestructsAfterTtlAndIsLabelledForTheReaper() {
        assertThat(run.subList(run.size() - 3, run.size()))
                .containsExactly("interviewprep/sandbox-java:21", "/opt/sandbox/hold.sh", "120");
        assertThat(pairs()).contains("--label interviewprep.sandbox=true", "--label interviewprep.expires-at=1900000000");
    }

    @Test
    void holdScriptIsPidOneSoTheBetweenTestPurgeCannotKillTheContainer() {
        // With --init, PID 1 would be tini and the keep-alive its child: run.sh's `kill -9 -1` would kill it.
        assertThat(run).doesNotContain("--init");
    }

    @Test
    void execPassesStdinFlagOnlyWhenNeeded() {
        assertThat(DockerCommands.exec("docker", "c1", true, List.of("java", "Main")))
                .containsExactly("docker", "exec", "--interactive", "c1", "java", "Main");
        assertThat(DockerCommands.exec("docker", "c1", false, List.of("javac", "Main.java")))
                .containsExactly("docker", "exec", "c1", "javac", "Main.java");
    }

    @Test
    void rejectsUnsafeContainerNames() {
        assertThatThrownBy(() -> new SandboxSpec("x; rm -rf /", "img", 512, 1, 64, 64, 16, 1, 10, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** "flag value" strings for every flag followed by a value, to assert on pairs regardless of order. */
    private List<String> pairs() {
        return java.util.stream.IntStream.range(0, run.size() - 1)
                .filter(i -> run.get(i).startsWith("--"))
                .mapToObj(i -> run.get(i) + " " + run.get(i + 1))
                .toList();
    }
}
