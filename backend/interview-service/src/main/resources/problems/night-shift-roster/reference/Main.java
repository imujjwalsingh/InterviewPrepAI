import java.io.IOException;

/** Reference: tree DP (take / skip) over a reverse BFS order, no recursion. O(n). */
public class Main {
    private static byte[] buf;
    private static int pos;

    public static void main(String[] args) throws IOException {
        buf = System.in.readAllBytes();
        int n = (int) nextLong();
        long[] a = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            a[i] = nextLong();
        }
        // children as linked lists: head[v] = first child, next[c] = next sibling
        int[] head = new int[n + 1];
        int[] next = new int[n + 1];
        for (int i = 2; i <= n; i++) {
            int parent = (int) nextLong();
            next[i] = head[parent];
            head[parent] = i;
        }

        int[] order = new int[n];
        int size = 0;
        order[size++] = 1;
        for (int k = 0; k < size; k++) {
            for (int child = head[order[k]]; child != 0; child = next[child]) {
                order[size++] = child;
            }
        }

        long[] take = new long[n + 1];
        long[] skip = new long[n + 1];
        for (int k = n - 1; k >= 0; k--) {
            int v = order[k];
            long withV = a[v];
            long withoutV = 0;
            for (int child = head[v]; child != 0; child = next[child]) {
                withV += skip[child];
                withoutV += Math.max(take[child], skip[child]);
            }
            take[v] = withV;
            skip[v] = withoutV;
        }
        System.out.println(Math.max(take[1], skip[1]));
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
