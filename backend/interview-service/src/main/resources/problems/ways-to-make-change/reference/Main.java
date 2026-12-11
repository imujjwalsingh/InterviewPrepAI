import java.io.IOException;

/** Reference: coin-outer / amount-inner counting DP modulo 1e9+7. O(n*A) time, O(A) space. */
public class Main {
    private static final int MOD = 1_000_000_007;
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        int amount = (int) nextLong();
        int[] ways = new int[amount + 1];
        ways[0] = 1;
        for (int k = 0; k < n; k++) {
            int coin = (int) nextLong();
            for (int x = coin; x <= amount; x++) {
                int sum = ways[x] + ways[x - coin];
                ways[x] = sum >= MOD ? sum - MOD : sum;
            }
        }
        System.out.println(ways[amount]);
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
