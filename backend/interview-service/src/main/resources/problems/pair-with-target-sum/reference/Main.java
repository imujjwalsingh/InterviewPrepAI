import java.io.IOException;
import java.util.HashMap;

/** Reference: one pass with a hash map from weight to its first index. O(n) time, O(n) space. */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        long target = nextLong();
        HashMap<Long, Integer> firstIndex = new HashMap<>(2 * n);
        for (int j = 1; j <= n; j++) {
            long a = nextLong();
            Integer i = firstIndex.get(target - a);
            if (i != null) {
                System.out.println(i + " " + j);
                return;
            }
            firstIndex.putIfAbsent(a, j);
        }
        System.out.println("-1 -1");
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
