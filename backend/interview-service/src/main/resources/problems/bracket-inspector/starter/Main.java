import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {

    /** Return true if every bracket in s is properly matched and nested (letters are ignored). */
    static boolean solve(String s) {
        // TODO: implement your solution here
        return false;
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            String line = in.readLine().trim();
            out.append(solve(line) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }
}
