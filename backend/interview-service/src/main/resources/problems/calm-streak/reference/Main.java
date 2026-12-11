import java.io.IOException;

/** Reference: sliding window with letter counts. O(n) time, O(1) extra space. */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        int k = (int) nextLong();
        while (buf[pos] <= ' ') pos++;
        int base = pos;

        int[] count = new int[26];
        int distinct = 0;
        int bestLength = 0;
        int bestStart = 0;
        int left = 0;
        for (int right = 0; right < n; right++) {
            if (count[buf[base + right] - 'a']++ == 0) {
                distinct++;
            }
            while (distinct > k) {
                if (--count[buf[base + left] - 'a'] == 0) {
                    distinct--;
                }
                left++;
            }
            if (right - left + 1 > bestLength) {
                bestLength = right - left + 1;
                bestStart = left;
            }
        }
        System.out.println(bestLength + " " + (bestStart + 1));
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
