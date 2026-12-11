package com.interviewprep.worker.sandbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Captures a process stream without letting it grow unbounded: keeps the first {@code cap} bytes plus a rolling
 * tail of the last {@link #TAIL_BYTES}. The tail matters for stderr, where run.sh writes its metadata line last,
 * after a program may already have printed a 100 KB stack trace.
 *
 * <p>Stops reading and calls {@code onOverflow} as soon as the cap is exceeded when {@code killOnOverflow} is set
 * (stdout: an output flood is a verdict, and the process should die now rather than at the time limit).
 * Otherwise keeps draining so the child never blocks on a full pipe.
 */
public final class BoundedOutput {

    static final int TAIL_BYTES = 2048;

    private final int cap;
    private final boolean killOnOverflow;
    private final ByteArrayOutputStream head;
    private final byte[] tail = new byte[TAIL_BYTES];
    private int tailLength;
    private long totalBytes;
    private volatile boolean overflowed;

    public BoundedOutput(int cap, boolean killOnOverflow) {
        this.cap = cap;
        this.killOnOverflow = killOnOverflow;
        this.head = new ByteArrayOutputStream(Math.min(cap, 64 * 1024));
    }

    /** Reads until EOF (or overflow, if killing). Runs on its own thread; never throws. */
    public void drain(InputStream in, Runnable onOverflow) {
        byte[] buffer = new byte[8192];
        try (in) {
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (append(buffer, n) && killOnOverflow) {
                    onOverflow.run();
                    return;
                }
            }
        } catch (IOException ignored) {
            // Stream closed because the process was destroyed: what we captured so far is the result.
        }
    }

    /** @return true if this chunk pushed the output over the cap */
    synchronized boolean append(byte[] chunk, int length) {
        totalBytes += length;
        int headRoom = cap - head.size();
        if (headRoom > 0) {
            head.write(chunk, 0, Math.min(headRoom, length));
        }
        if (length > headRoom) {
            int start = Math.max(headRoom, 0);
            appendTail(chunk, start, length - start);
            boolean firstOverflow = !overflowed;
            overflowed = true;
            return firstOverflow;
        }
        return false;
    }

    private void appendTail(byte[] chunk, int offset, int length) {
        if (length >= TAIL_BYTES) {
            System.arraycopy(chunk, offset + length - TAIL_BYTES, tail, 0, TAIL_BYTES);
            tailLength = TAIL_BYTES;
            return;
        }
        int keep = Math.min(tailLength, TAIL_BYTES - length);
        System.arraycopy(tail, tailLength - keep, tail, 0, keep);
        System.arraycopy(chunk, offset, tail, keep, length);
        tailLength = keep + length;
    }

    public boolean overflowed() {
        return overflowed;
    }

    public synchronized long totalBytes() {
        return totalBytes;
    }

    /** Head only: what was produced within the cap. */
    public synchronized String head() {
        return head.toString(StandardCharsets.UTF_8);
    }

    /** Head, plus a truncation marker and the tail when the cap was exceeded. */
    public synchronized String text() {
        if (!overflowed) {
            return head();
        }
        return head() + "\n...[truncated " + (totalBytes - head.size() - tailLength) + " bytes]...\n"
                + new String(Arrays.copyOf(tail, tailLength), StandardCharsets.UTF_8);
    }
}
