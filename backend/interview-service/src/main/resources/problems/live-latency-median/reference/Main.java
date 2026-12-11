import java.io.IOException;
import java.util.Collections;
import java.util.PriorityQueue;

/** Reference: max-heap for the lower half, min-heap for the upper half. O(n log n). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        PriorityQueue<Long> low = new PriorityQueue<>(Collections.reverseOrder()); // smaller half
        PriorityQueue<Long> high = new PriorityQueue<>();                          // larger half
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            long x = nextLong();
            if (low.isEmpty() || x <= low.peek()) {
                low.offer(x);
            } else {
                high.offer(x);
            }
            if (low.size() > high.size() + 1) {
                high.offer(low.poll());
            } else if (high.size() > low.size()) {
                low.offer(high.poll());
            }
            if (low.size() > high.size()) {
                out.append(low.peek());
            } else {
                appendHalf(out, low.peek() + high.peek());
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    /** Appends sum / 2 exactly, without floating point and without scientific notation. */
    private static void appendHalf(StringBuilder out, long sum) {
        if ((sum & 1) == 0) {
            out.append(sum / 2);
            return;
        }
        long floor = Math.floorDiv(sum, 2); // value = floor + 0.5
        if (floor >= 0) {
            out.append(floor).append(".5");
        } else {
            out.append('-').append(-floor - 1).append(".5");
        }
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
