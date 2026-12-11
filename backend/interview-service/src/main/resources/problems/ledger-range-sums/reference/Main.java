import java.io.IOException;

/** Reference: 64-bit prefix sums, each query answered in O(1). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        int q = (int) nextLong();
        long[] pre = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            pre[i] = pre[i - 1] + nextLong();
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int l = (int) nextLong();
            int r = (int) nextLong();
            out.append(pre[r] - pre[l - 1]).append('\n');
        }
        System.out.print(out);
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
