import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.StringTokenizer;

public class Main {

    /** Return medians[i] = median of x[0..i] for every prefix, in order. */
    static double[] solve(int n, long[] x) {
        // TODO: implement your solution here
        return new double[n];
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        long[] x = new long[n];
        for (int i = 0; i < n; i++) {
            x[i] = nextLong();
        }
        double[] medians = solve(n, x);
        StringBuilder out = new StringBuilder();
        for (double median : medians) {
            out.append(String.format(Locale.ROOT, "%.1f", median)).append('\n');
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
