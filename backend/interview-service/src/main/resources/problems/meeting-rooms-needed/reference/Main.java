import java.io.IOException;
import java.util.Arrays;
import java.util.PriorityQueue;

/** Reference: sort by start, min-heap of end times of occupied rooms. O(n log n). */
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
            order[i] = (start[i] << 20) | i;
        }
        Arrays.sort(order);
        PriorityQueue<Long> roomsFreeAt = new PriorityQueue<>();
        int best = 0;
        for (long code : order) {
            int i = (int) (code & ((1 << 20) - 1));
            if (!roomsFreeAt.isEmpty() && roomsFreeAt.peek() <= start[i]) {
                roomsFreeAt.poll();
            }
            roomsFreeAt.offer(end[i]);
            best = Math.max(best, roomsFreeAt.size());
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
