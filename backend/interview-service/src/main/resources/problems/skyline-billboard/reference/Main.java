import java.io.IOException;

/** Reference: monotonic stack of increasing heights with a 0-height sentinel. O(n). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        long[] h = new long[n + 1];
        for (int i = 0; i < n; i++) {
            h[i] = nextLong();
        }
        h[n] = 0; // sentinel flushes the stack at the end

        int[] stack = new int[n + 1];
        int top = 0;
        long best = 0;
        for (int i = 0; i <= n; i++) {
            while (top > 0 && h[stack[top - 1]] > h[i]) {
                int t = stack[--top];
                int left = top > 0 ? stack[top - 1] : -1;
                best = Math.max(best, h[t] * (i - left - 1));
            }
            stack[top++] = i;
        }
        System.out.println(best);
    }

    private static long nextLong() {
        while (buf[pos] <= ' ') pos++;
        boolean negative = buf[pos] == '-';
        if (negative) pos++;
        long value = 0;
        while (pos < buf.length && buf[pos] > ' ') value = value * 10 + (buf[pos++] - '0');
        return negative ? -value : value;
    }
}
