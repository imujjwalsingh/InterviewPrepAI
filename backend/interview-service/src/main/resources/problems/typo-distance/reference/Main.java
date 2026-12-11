import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Reference: edit-distance DP with two rolling rows. O(|A|*|B|) time, O(|B|) memory. */
public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in), 1 << 16);
        char[] a = in.readLine().trim().toCharArray();
        char[] b = in.readLine().trim().toCharArray();
        int m = b.length;
        int[] previous = new int[m + 1];
        int[] current = new int[m + 1];
        for (int j = 0; j <= m; j++) {
            previous[j] = j;
        }
        for (int i = 1; i <= a.length; i++) {
            current[0] = i;
            char ai = a[i - 1];
            for (int j = 1; j <= m; j++) {
                if (ai == b[j - 1]) {
                    current[j] = previous[j - 1];
                } else {
                    current[j] = 1 + Math.min(previous[j - 1], Math.min(previous[j], current[j - 1]));
                }
            }
            int[] swap = previous;
            previous = current;
            current = swap;
        }
        System.out.println(previous[m]);
    }
}
