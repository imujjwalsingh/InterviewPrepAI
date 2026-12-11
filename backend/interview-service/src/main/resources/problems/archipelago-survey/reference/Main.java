import java.io.IOException;

/** Reference: iterative BFS flood fill with an int queue. O(r*c). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int r = (int) nextLong();
        int c = (int) nextLong();
        boolean[] land = new boolean[r * c];
        for (int i = 0; i < r; i++) {
            while (buf[pos] <= ' ') pos++;
            for (int j = 0; j < c; j++) {
                land[i * c + j] = buf[pos++] == '#';
            }
        }

        int[] queue = new int[r * c];
        int islands = 0;
        int largest = 0;
        for (int startCell = 0; startCell < r * c; startCell++) {
            if (!land[startCell]) {
                continue;
            }
            islands++;
            int head = 0;
            int tail = 0;
            queue[tail++] = startCell;
            land[startCell] = false; // visited
            while (head < tail) {
                int cell = queue[head++];
                int row = cell / c;
                int col = cell % c;
                if (row > 0 && land[cell - c]) { land[cell - c] = false; queue[tail++] = cell - c; }
                if (row < r - 1 && land[cell + c]) { land[cell + c] = false; queue[tail++] = cell + c; }
                if (col > 0 && land[cell - 1]) { land[cell - 1] = false; queue[tail++] = cell - 1; }
                if (col < c - 1 && land[cell + 1]) { land[cell + 1] = false; queue[tail++] = cell + 1; }
            }
            largest = Math.max(largest, tail);
        }
        System.out.println(islands + " " + largest);
    }

    private static long nextLong() {
        while (buf[pos] <= ' ') pos++;
        boolean negative = buf[pos] == '-';
        if (negative) pos++;
        long value = 0;
        while (pos < buf.length && buf[pos] > ' ') value = value * 10 + (buf[pos++] - '0');
        return negative ? -value : value;
    }
}
