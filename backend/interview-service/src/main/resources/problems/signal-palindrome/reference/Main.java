import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Reference: two pointers skipping non-alphanumerics. O(n) time, O(1) extra space. */
public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in), 1 << 16);
        String s = in.readLine();
        if (s == null) {
            s = "";
        }
        int i = 0;
        int j = s.length() - 1;
        boolean palindrome = true;
        while (i < j) {
            while (i < j && !counts(s.charAt(i))) i++;
            while (i < j && !counts(s.charAt(j))) j--;
            if (lower(s.charAt(i)) != lower(s.charAt(j))) {
                palindrome = false;
                break;
            }
            i++;
            j--;
        }
        System.out.println(palindrome ? "YES" : "NO");
    }

    private static boolean counts(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9');
    }

    private static char lower(char c) {
        return c >= 'A' && c <= 'Z' ? (char) (c + ('a' - 'A')) : c;
    }
}
