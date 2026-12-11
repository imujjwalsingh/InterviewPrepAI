import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /**
     * Employees are 1..n. a[i] is the alertness of employee i (a[0] unused).
     * manager[i] is the direct manager of employee i for i >= 2 (manager[0] and manager[1] unused).
     * Return the maximum total alertness of a valid night-shift roster.
     */
    static long solve(int n, long[] a, int[] manager) {
        // TODO: implement your solution here
        return 0;
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        long[] a = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            a[i] = nextLong();
        }
        int[] manager = new int[n + 1];
        for (int i = 2; i <= n; i++) {
            manager[i] = nextInt();
        }
        System.out.println(solve(n, a, manager));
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
