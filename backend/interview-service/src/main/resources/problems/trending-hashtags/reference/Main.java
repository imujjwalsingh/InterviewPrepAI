import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

/** Reference: hash map counts + size-k min-heap of the weakest entry. O(n + m log k). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = Integer.parseInt(nextToken());
        int k = Integer.parseInt(nextToken());
        HashMap<String, Integer> counts = new HashMap<>();
        for (int i = 0; i < n; i++) {
            counts.merge(nextToken(), 1, Integer::sum);
        }
        // Weakest on top: lower count first; for equal counts, the alphabetically later tag first.
        PriorityQueue<Map.Entry<String, Integer>> heap = new PriorityQueue<>((a, b) -> {
            int byCount = Integer.compare(a.getValue(), b.getValue());
            return byCount != 0 ? byCount : b.getKey().compareTo(a.getKey());
        });
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            heap.offer(entry);
            if (heap.size() > k) {
                heap.poll();
            }
        }
        Deque<Map.Entry<String, Integer>> ranked = new ArrayDeque<>();
        while (!heap.isEmpty()) {
            ranked.push(heap.poll());
        }
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, Integer> entry : ranked) {
            out.append(entry.getKey()).append(' ').append(entry.getValue()).append('\n');
        }
        System.out.print(out);
    }

    private static String nextToken() {
        while (buf[pos] <= ' ') pos++;
        int start = pos;
        while (pos < buf.length && buf[pos] > ' ') pos++;
        return new String(buf, start, pos - start, StandardCharsets.US_ASCII);
    }
}
