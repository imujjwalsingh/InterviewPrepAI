package com.interviewprep.worker.language;

import com.interviewprep.contract.Language;
import java.util.List;
import java.util.Optional;

/**
 * Everything language-specific about running code. Adding C++ or JS means one new implementation plus a sandbox
 * image; the execution flow and judge don't change.
 */
public interface LanguageProfile {

    Language language();

    /** Sandbox image name, e.g. interviewprep/sandbox-java:21. */
    String image();

    /** Where the code goes and what to launch, derived from the code (e.g. the Java public class name). */
    SourceFile sourceFile(String code);

    /** Compile/syntax-check command, run inside the container, or empty for none. */
    Optional<List<String>> compileCommand(SourceFile source);

    /** Command that runs the program; run.sh wraps it with timing and limits. */
    List<String> runCommand(SourceFile source, int memoryLimitMb);

    /** Container cgroup limit: the problem's limit plus runtime overhead (JVM metaspace, code cache, javac). */
    int containerMemoryMb(int memoryLimitMb);

    /** Extra wall time for runtime start-up (JVM boot), added on top of the problem's time limit. */
    int startupAllowanceMs();

    /** Does this stderr show the program ran out of its memory budget (as opposed to crashing)? */
    boolean isOutOfMemory(String stderr);

    /** Maps sandbox paths in compiler output to "Line N:" so the candidate sees editor line numbers. */
    String cleanCompilerOutput(String raw, SourceFile source);

    /**
     * @param fileName   file name inside /sandbox/src
     * @param entryPoint main class (Java) or script path (Python)
     */
    record SourceFile(String fileName, String entryPoint) {
    }
}
