package com.interviewprep.worker.language;

import com.interviewprep.contract.Language;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java 21. The file is named after the public class (so {@code public class Solution} compiles), a package
 * declaration is honoured, and the heap limit equals the problem's memory limit, so a heap overflow surfaces as a
 * clean {@code OutOfMemoryError} (MLE) rather than a kernel kill.
 */
public class JavaProfile implements LanguageProfile {

    static final int JVM_OVERHEAD_MB = 256;
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");
    private static final Pattern PUBLIC_CLASS = Pattern.compile(
            "(?m)^\\s*public\\s+(?:(?:final|abstract|static|sealed|non-sealed|strictfp)\\s+)*(?:class|record|enum|interface)\\s+([A-Za-z_$][A-Za-z0-9_$]*)");
    private static final Pattern PACKAGE = Pattern.compile("(?m)^\\s*package\\s+([A-Za-z_$][A-Za-z0-9_$.]*)\\s*;");

    private final String image;
    private final int minContainerMemoryMb;

    public JavaProfile(String image, int minContainerMemoryMb) {
        this.image = image;
        this.minContainerMemoryMb = minContainerMemoryMb;
    }

    @Override
    public Language language() {
        return Language.JAVA;
    }

    @Override
    public String image() {
        return image;
    }

    @Override
    public SourceFile sourceFile(String code) {
        String className = "Main";
        Matcher cls = PUBLIC_CLASS.matcher(stripComments(code));
        if (cls.find() && IDENTIFIER.matcher(cls.group(1)).matches()) {
            className = cls.group(1);
        }
        Matcher pkg = PACKAGE.matcher(stripComments(code));
        String entryPoint = pkg.find() ? pkg.group(1) + "." + className : className;
        return new SourceFile(className + ".java", entryPoint);
    }

    @Override
    public Optional<List<String>> compileCommand(SourceFile source) {
        return Optional.of(List.of("timeout", "-s", "KILL", "15s",
                "javac", "-J-Xmx256m", "-J-XX:+UseSerialGC", "-J-XX:TieredStopAtLevel=1",
                "-encoding", "UTF-8", "-nowarn", "-d", "/sandbox/out", "/sandbox/src/" + source.fileName()));
    }

    @Override
    public List<String> runCommand(SourceFile source, int memoryLimitMb) {
        return List.of("java",
                "-XX:+UseSerialGC",       // 1 CPU: the simplest collector, fewest threads
                "-XX:-UsePerfData",       // no hsperfdata file in /tmp
                "-Xss64m",                // deep recursion (DFS) is legitimate in interview problems
                "-Xms16m",
                "-Xmx" + memoryLimitMb + "m",
                "-cp", "/sandbox/out",
                source.entryPoint());
    }

    @Override
    public int containerMemoryMb(int memoryLimitMb) {
        return Math.max(minContainerMemoryMb, memoryLimitMb + JVM_OVERHEAD_MB);
    }

    @Override
    public int startupAllowanceMs() {
        return 400;
    }

    @Override
    public boolean isOutOfMemory(String stderr) {
        return stderr != null
                && stderr.contains("java.lang.OutOfMemoryError")
                // "unable to create native thread" is the PID limit (a thread bomb), not memory
                && !stderr.contains("unable to create native thread");
    }

    @Override
    public String cleanCompilerOutput(String raw, SourceFile source) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("(?m)^/sandbox/src/" + Pattern.quote(source.fileName()) + ":(\\d+): ", "Line $1: ")
                .strip();
    }

    /** Good enough to keep commented-out "public class Foo" from confusing the detection. */
    private static String stripComments(String code) {
        return code.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }
}
