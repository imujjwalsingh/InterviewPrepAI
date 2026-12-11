import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Reference: stack of unmatched openers per line. O(L) time per line. */
public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in), 1 << 16);
        int t = Integer.parseInt(in.readLine().trim());
        char[] stack = new char[10_001];
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            out.append(balanced(in.readLine(), stack) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    private static boolean balanced(String s, char[] stack) {
        int top = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '(', '[', '{' -> stack[top++] = c;
                case ')', ']', '}' -> {
                    char open = c == ')' ? '(' : c == ']' ? '[' : '{';
                    if (top == 0 || stack[--top] != open) {
                        return false;
                    }
                }
                default -> {
                    // letters are ignored
                }
            }
        }
        return top == 0;
    }
}
