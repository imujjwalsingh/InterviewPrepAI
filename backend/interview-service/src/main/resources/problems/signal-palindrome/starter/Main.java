import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {

    /** Return true if s is a palindrome when only letters and digits count and case is ignored. */
    static boolean solve(String s) {
        // TODO: implement your solution here
        return false;
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine();
        if (s == null) {
            s = "";
        }
        System.out.println(solve(s) ? "YES" : "NO");
    }
}
