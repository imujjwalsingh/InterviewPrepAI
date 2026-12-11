package com.interviewprep.worker.language;

import static org.assertj.core.api.Assertions.assertThat;

import com.interviewprep.worker.language.LanguageProfile.SourceFile;
import org.junit.jupiter.api.Test;

class JavaProfileTest {

    private final JavaProfile profile = new JavaProfile("img", 384);

    @Test
    void defaultsToMain() {
        assertThat(profile.sourceFile("class Main { public static void main(String[] a) {} }"))
                .isEqualTo(new SourceFile("Main.java", "Main"));
    }

    @Test
    void usesThePublicClassName() {
        assertThat(profile.sourceFile("import java.util.*;\npublic final class Solution {}\nclass Helper {}"))
                .isEqualTo(new SourceFile("Solution.java", "Solution"));
    }

    @Test
    void honoursPackageDeclarations() {
        assertThat(profile.sourceFile("package com.me;\n\npublic class App {}"))
                .isEqualTo(new SourceFile("App.java", "com.me.App"));
    }

    @Test
    void ignoresCommentedOutClasses() {
        assertThat(profile.sourceFile("// public class Old {}\n/* public class Older {} */\npublic class New {}"))
                .isEqualTo(new SourceFile("New.java", "New"));
    }

    @Test
    void rewritesCompilerPathsToEditorLineNumbers() {
        String raw = "/sandbox/src/Main.java:5: error: ';' expected\n        int x = 1\n                 ^\n1 error";
        assertThat(profile.cleanCompilerOutput(raw, new SourceFile("Main.java", "Main")))
                .startsWith("Line 5: error: ';' expected")
                .doesNotContain("/sandbox");
    }

    @Test
    void heapLimitIsTheProblemLimitAndTheContainerAddsHeadroom() {
        assertThat(profile.runCommand(new SourceFile("Main.java", "Main"), 256)).contains("-Xmx256m");
        assertThat(profile.containerMemoryMb(256)).isEqualTo(512);
        assertThat(profile.containerMemoryMb(64)).isEqualTo(384);
    }
}
