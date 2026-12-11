import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /**
     * a is 0-based here. Return the 1-based pair {i, j} (i < j) with a[i-1] + a[j-1] == target,
     * using the smallest j and then the smallest i, or {-1, -1} if there is no such pair.
     */
    static int[] solve(int n, long target, long[] a) {
        // TODO: implement your solution here
        return new int[] {-1, -1};
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        long target = nextLong();
        long[] a = new long[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextLong();
        }
        int[] answer = solve(n, target, a);
        System.out.println(answer[0] + " " + answer[1]);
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
