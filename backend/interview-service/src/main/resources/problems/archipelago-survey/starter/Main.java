import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {

    /** grid[i] is row i ('#' = land, '.' = water). Return {numberOfIslands, largestIslandSize}. */
    static int[] solve(int r, int c, char[][] grid) {
        // TODO: implement your solution here
        return new int[] {0, 0};
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int r = Integer.parseInt(first.nextToken());
        int c = Integer.parseInt(first.nextToken());
        char[][] grid = new char[r][];
        for (int i = 0; i < r; i++) {
            grid[i] = in.readLine().trim().toCharArray();
        }
        int[] answer = solve(r, c, grid);
        System.out.println(answer[0] + " " + answer[1]);
    }
}
