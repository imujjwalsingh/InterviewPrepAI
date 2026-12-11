import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Reference: sorted backtracking with pruning and same-level duplicate skipping. */
public class Main {
    private static byte[] buf;
    private static int pos;

    private static int[] prices;
    private static final int[] path = new int[64];
    private static final List<String> bundles = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        int budget = (int) nextLong();
        prices = new int[n];
        for (int i = 0; i < n; i++) {
            prices[i] = (int) nextLong();
        }
        Arrays.sort(prices);
        dfs(0, budget, 0);

        StringBuilder out = new StringBuilder();
        out.append(bundles.size()).append('\n');
        for (String bundle : bundles) {
            out.append(bundle).append('\n');
        }
        System.out.print(out);
    }

    private static void dfs(int start, int remaining, int depth) {
        if (remaining == 0) {
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < depth; i++) {
                if (i > 0) line.append(' ');
                line.append(path[i]);
            }
            bundles.add(line.toString());
            return;
        }
        for (int i = start; i < prices.length; i++) {
            if (i > start && prices[i] == prices[i - 1]) {
                continue; // same price already tried at this level
            }
            if (prices[i] > remaining) {
                break; // sorted: every later price is too expensive as well
            }
            path[depth] = prices[i];
            dfs(i + 1, remaining - prices[i], depth + 1);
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
