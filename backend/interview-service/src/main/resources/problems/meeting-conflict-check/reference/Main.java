import java.io.IOException;
import java.util.Arrays;

/** Reference: sort by start, compare neighbours. O(n log n). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        long[] start = new long[n];
        long[] end = new long[n];
        long[] order = new long[n];
        for (int i = 0; i < n; i++) {
            start[i] = nextLong();
            end[i] = nextLong();
            order[i] = (start[i] << 20) | i; // start (<= 2^30) in the high bits, index in the low 20 bits
        }
        Arrays.sort(order);
        boolean ok = true;
        long previousEnd = Long.MIN_VALUE;
        for (long code : order) {
            int i = (int) (code & ((1 << 20) - 1));
            if (start[i] < previousEnd) {
                ok = false;
                break;
            }
            previousEnd = end[i];
        }
        System.out.println(ok ? "YES" : "NO");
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
