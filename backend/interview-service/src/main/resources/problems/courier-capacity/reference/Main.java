import java.io.IOException;

/** Reference: binary search on capacity with a greedy day counter. O(n log W). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        int d = (int) nextLong();
        int[] w = new int[n];
        long lo = 0;
        long hi = 0;
        for (int i = 0; i < n; i++) {
            w[i] = (int) nextLong();
            lo = Math.max(lo, w[i]);
            hi += w[i];
        }
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (daysNeeded(w, mid) <= d) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        System.out.println(lo);
    }

    private static int daysNeeded(int[] w, long capacity) {
        int days = 1;
        long load = 0;
        for (int weight : w) {
            if (load + weight > capacity) {
                days++;
                load = 0;
            }
            load += weight;
        }
        return days;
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
