package com.interviewprep.worker.sandbox;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class BoundedOutputTest {

    @Test
    void keepsEverythingUnderTheCap() {
        BoundedOutput out = new BoundedOutput(100, true);
        AtomicBoolean killed = new AtomicBoolean();
        out.drain(stream("hello"), () -> killed.set(true));
        assertThat(out.head()).isEqualTo("hello");
        assertThat(out.overflowed()).isFalse();
        assertThat(killed).isFalse();
    }

    @Test
    void killsOnOverflowWhenAsked() {
        BoundedOutput out = new BoundedOutput(10, true);
        AtomicBoolean killed = new AtomicBoolean();
        out.drain(stream("x".repeat(50)), () -> killed.set(true));
        assertThat(out.overflowed()).isTrue();
        assertThat(killed).isTrue();
        assertThat(out.head()).hasSize(10);
    }

    @Test
    void keepsTheTailSoTheMetaLineSurvivesAHugeStackTrace() {
        BoundedOutput err = new BoundedOutput(1024, false);
        String trace = "at Foo.bar(Main.java:1)\n".repeat(10_000);
        String meta = "__SANDBOX_META__ exit=1 timeMs=12 memKb=3";
        err.drain(stream(trace + meta + "\n"), () -> { });
        assertThat(err.overflowed()).isTrue();
        assertThat(err.text()).contains("[truncated").endsWith(meta + "\n");
        assertThat(RunMeta.parse(err.text())).contains(new RunMeta(1, 12, 3));
    }

    private static ByteArrayInputStream stream(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }
}
