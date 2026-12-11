package com.interviewprep.worker.language;

import com.interviewprep.contract.Language;
import java.util.List;
import java.util.Optional;

/**
 * Python 3.12. There is no heap flag, so memory is bounded by the container cgroup alone (problem limit + a small
 * interpreter allowance); a kernel OOM kill is mapped to MLE by the judge. {@code py_compile} gives syntax errors a
 * proper COMPILATION_ERROR verdict instead of a runtime crash on test 1.
 */
public class PythonProfile implements LanguageProfile {

    static final int INTERPRETER_OVERHEAD_MB = 64;
    private static final SourceFile MAIN = new SourceFile("main.py", "/sandbox/src/main.py");

    private final String image;
    private final int minContainerMemoryMb;

    public PythonProfile(String image, int minContainerMemoryMb) {
        this.image = image;
        this.minContainerMemoryMb = minContainerMemoryMb;
    }

    @Override
    public Language language() {
        return Language.PYTHON;
    }

    @Override
    public String image() {
        return image;
    }

    @Override
    public SourceFile sourceFile(String code) {
        return MAIN;
    }

    @Override
    public Optional<List<String>> compileCommand(SourceFile source) {
        return Optional.of(List.of("timeout", "-s", "KILL", "10s", "python3", "-m", "py_compile", source.entryPoint()));
    }

    @Override
    public List<String> runCommand(SourceFile source, int memoryLimitMb) {
        return List.of("python3", "-I", "-B", source.entryPoint());
    }

    @Override
    public int containerMemoryMb(int memoryLimitMb) {
        return Math.max(minContainerMemoryMb, memoryLimitMb + INTERPRETER_OVERHEAD_MB);
    }

    @Override
    public int startupAllowanceMs() {
        return 100;
    }

    @Override
    public boolean isOutOfMemory(String stderr) {
        return stderr != null && stderr.contains("MemoryError");
    }

    @Override
    public String cleanCompilerOutput(String raw, SourceFile source) {
        if (raw == null) {
            return "";
        }
        return raw.replace("File \"" + source.entryPoint() + "\", line ", "Line ").strip();
    }
}
