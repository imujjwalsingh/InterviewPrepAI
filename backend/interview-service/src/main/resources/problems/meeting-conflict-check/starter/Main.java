import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /** meetings[i] = {s, e} for the half-open interval [s, e). Return true if no two meetings overlap. */
    static boolean solve(int n, long[][] meetings) {
        // TODO: implement your solution here
        return false;
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        long[][] meetings = new long[n][2];
        for (int i = 0; i < n; i++) {
            meetings[i][0] = nextLong();
            meetings[i][1] = nextLong();
        }
        System.out.println(solve(n, meetings) ? "YES" : "NO");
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
