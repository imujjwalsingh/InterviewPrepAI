import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {

    /**
     * Return every distinct bundle whose prices sum to exactly budget.
     * Each bundle is a list of prices in non-decreasing order; bundles may be in any order.
     */
    static List<List<Integer>> solve(int n, int budget, int[] prices) {
        // TODO: implement your solution here
        return new ArrayList<>();
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        int budget = nextInt();
        int[] prices = new int[n];
        for (int i = 0; i < n; i++) {
            prices[i] = nextInt();
        }
        List<List<Integer>> bundles = solve(n, budget, prices);
        StringBuilder out = new StringBuilder();
        out.append(bundles.size()).append('\n');
        for (List<Integer> bundle : bundles) {
            for (int i = 0; i < bundle.size(); i++) {
                if (i > 0) out.append(' ');
                out.append(bundle.get(i));
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    // ---- input helpers: you can leave these as they are ----
    private static final BufferedReader IN = new BufferedReader(new InputStreamReader(System.in));
    private static StringTokenizer tokens = new StringTokenizer("");

    private static String next() throws IOException {
        while (!tokens.hasMoreTokens()) {
            tokens = new StringTokenizer(IN.readLine());
        }
        return tokens.nextToken();
    }

    private static int nextInt() throws IOException {
        return Integer.parseInt(next());
    }
}
