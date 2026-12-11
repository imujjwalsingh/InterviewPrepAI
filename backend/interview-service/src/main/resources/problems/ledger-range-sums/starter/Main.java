import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /**
     * a is 0-based (a[0] is day 1). queries[k] = {l, r}, 1-based and inclusive.
     * Return the answer for every query, in order.
     */
    static long[] solve(int n, long[] a, int[][] queries) {
        // TODO: implement your solution here
        return new long[queries.length];
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        int q = nextInt();
        long[] a = new long[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextLong();
        }
        int[][] queries = new int[q][2];
        for (int k = 0; k < q; k++) {
            queries[k][0] = nextInt();
            queries[k][1] = nextInt();
        }
        long[] answers = solve(n, a, queries);
        StringBuilder out = new StringBuilder();
        for (long answer : answers) {
            out.append(answer).append('\n');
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

    private static long nextLong() throws IOException {
        return Long.parseLong(next());
    }
}
