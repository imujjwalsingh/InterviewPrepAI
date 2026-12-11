import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /** w holds the parcel weights in queue order. Return the minimum van capacity to finish within d days. */
    static long solve(int n, int d, int[] w) {
        // TODO: implement your solution here
        return 0;
    }

    public static void main(String[] args) throws IOException {
        int n = nextInt();
        int d = nextInt();
        int[] w = new int[n];
        for (int i = 0; i < n; i++) {
            w[i] = nextInt();
        }
        System.out.println(solve(n, d, w));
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
