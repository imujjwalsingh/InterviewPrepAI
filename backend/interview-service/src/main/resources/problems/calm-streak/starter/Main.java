import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /**
     * Return {length, start} of the longest stretch of log with at most k distinct letters,
     * where start is 1-based and the earliest start wins ties.
     */
    static int[] solve(int n, int k, String log) {
        // TODO: implement your solution here
        return new int[] {0, 1};
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int k = Integer.parseInt(first.nextToken());
        String log = in.readLine().trim();
        int[] answer = solve(n, k, log);
        System.out.println(answer[0] + " " + answer[1]);
    }
}
