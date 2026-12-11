import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {

    /**
     * Return the top k tags in ranking order, each formatted as "tag count"
     * (more uses first; equal counts in dictionary order).
     */
    static List<String> solve(int n, int k, String[] tags) {
        // TODO: implement your solution here
        return new ArrayList<>();
    }

    public static void main(String[] args) throws IOException {
        int n = Integer.parseInt(next());
        int k = Integer.parseInt(next());
        String[] tags = new String[n];
        for (int i = 0; i < n; i++) {
            tags[i] = next();
        }
        StringBuilder out = new StringBuilder();
        for (String line : solve(n, k, tags)) {
            out.append(line).append('\n');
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
}
