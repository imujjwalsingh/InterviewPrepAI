import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

/** Deterministic test-input generator for the problem bank. Usage: java Gen.java <problemsRoot> */
public class Gen {
    static Path root;

    public static void main(String[] args) throws IOException {
        root = Path.of(args[0]);
        pairWithTargetSum();
        bracketInspector();
        ledgerRangeSums();
        signalPalindrome();
        meetingConflictCheck();
        calmStreak();
        courierCapacity();
        trendingHashtags();
        meetingRoomsNeeded();
        archipelagoSurvey();
        exactBudgetBundles();
        waysToMakeChange();
        liveLatencyMedian();
        skylineBillboard();
        typoDistance();
        nightShiftRoster();
        System.out.println("generated");
    }

    // ------------------------------------------------------------------ helpers
    static final Set<String> cleaned = new java.util.HashSet<>();

    static void w(String slug, int no, String content) {
        try {
            Path dir = root.resolve(slug).resolve("tests");
            Files.createDirectories(dir);
            if (cleaned.add(slug)) {
                try (Stream<Path> files = Files.list(dir)) {
                    for (Path p : files.toList()) Files.delete(p);
                }
            }
            if (!content.endsWith("\n")) content = content + "\n";
            Files.writeString(dir.resolve(String.format("%03d.in", no)), content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String join(long[] a) {
        StringBuilder sb = new StringBuilder(a.length * 8);
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    static String join(int[] a) {
        StringBuilder sb = new StringBuilder(a.length * 7);
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(' ');
            sb.append(a[i]);
        }
        return sb.toString();
    }

    static long between(Random r, long lo, long hi) { // inclusive
        return lo + (long) (r.nextDouble() * (hi - lo + 1));
    }

    static void shuffle(int[] a, Random r) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = a[i]; a[i] = a[j]; a[j] = t;
        }
    }

    // ------------------------------------------------------------------ 1
    static void pairWithTargetSum() {
        String s = "pair-with-target-sum";
        w(s, 1, "4 9\n2 7 11 15\n");
        w(s, 2, "5 10\n1 6 5 4 5\n");
        w(s, 3, "3 100\n1 2 3\n");
        w(s, 4, "2 8\n4 4\n");
        w(s, 5, "3 8\n4 1 2\n");
        w(s, 6, "6 -5\n10 -1 3 -4 -9 2\n");
        w(s, 7, "5 0\n0 1 -1 0 2\n");
        w(s, 8, "4 0\n1000000000 -1000000000 5 -5\n");
        {   // only pair involves the last element: all others even, target odd
            Random r = new Random(101);
            int n = 30000;
            long[] a = new long[n];
            for (int i = 0; i < n - 1; i++) a[i] = 2 * between(r, -50_000_000, 50_000_000);
            a[n - 1] = 2 * between(r, 0, 1000) + 1;
            int k = n / 3 + r.nextInt(n / 3);
            long target = a[k] + a[n - 1];
            w(s, 9, n + " " + target + "\n" + join(a) + "\n");
        }
        {   // no pair at all
            Random r = new Random(102);
            int n = 20000;
            long[] a = new long[n];
            for (int i = 0; i < n; i++) a[i] = 2 * between(r, -500_000, 500_000);
            w(s, 10, n + " 999999\n" + join(a) + "\n");
        }
    }

    // ------------------------------------------------------------------ 2
    static String randomBalanced(Random r, int maxLen, boolean letters) {
        StringBuilder sb = new StringBuilder();
        char[] open = {'(', '[', '{'};
        StringBuilder stack = new StringBuilder();
        while (sb.length() + stack.length() < maxLen - 1) {
            int choice = r.nextInt(10);
            if (letters && choice < 2) {
                sb.append((char) ('a' + r.nextInt(26)));
            } else if (choice < 6 || stack.length() == 0) {
                char o = open[r.nextInt(3)];
                sb.append(o);
                stack.append(o);
            } else {
                char o = stack.charAt(stack.length() - 1);
                stack.setLength(stack.length() - 1);
                sb.append(o == '(' ? ')' : o == '[' ? ']' : '}');
            }
        }
        for (int i = stack.length() - 1; i >= 0; i--) {
            char o = stack.charAt(i);
            sb.append(o == '(' ? ')' : o == '[' ? ']' : '}');
        }
        if (sb.length() == 0) sb.append("ok");
        return sb.toString();
    }

    static void bracketInspector() {
        String s = "bracket-inspector";
        w(s, 1, "3\n(a[b]{c})\n([)]\n{{\n");
        w(s, 2, "2\nabc\n)(\n");
        w(s, 3, "1\n(\n");
        w(s, 4, "1\n}\n");
        w(s, 5, "4\n()\n[]\n{}\n(]\n");
        w(s, 6, "3\nx\n{[()()]}\n{[(])}\n");
        {   // deepest nesting, balanced and broken in the middle
            Random r = new Random(201);
            char[] open = {'(', '[', '{'};
            StringBuilder o = new StringBuilder();
            for (int i = 0; i < 5000; i++) o.append(open[r.nextInt(3)]);
            StringBuilder c = new StringBuilder();
            for (int i = 4999; i >= 0; i--) {
                char ch = o.charAt(i);
                c.append(ch == '(' ? ')' : ch == '[' ? ']' : '}');
            }
            String balanced = o + c.toString();
            char[] broken = balanced.toCharArray();
            int mid = 5000 + 2500;
            broken[mid] = broken[mid] == ')' ? ']' : ')';
            w(s, 7, "2\n" + balanced + "\n" + new String(broken) + "\n");
        }
        {   // long random balanced lines with letters
            Random r = new Random(202);
            StringBuilder sb = new StringBuilder("10\n");
            for (int i = 0; i < 10; i++) sb.append(randomBalanced(r, 10_000, true)).append('\n');
            w(s, 8, sb.toString());
        }
        {   // long lines, about half corrupted by one extra or swapped bracket
            Random r = new Random(203);
            StringBuilder sb = new StringBuilder("10\n");
            for (int i = 0; i < 10; i++) {
                String line = randomBalanced(r, 9_990, i % 3 == 0);
                if (i % 2 == 1) {
                    char[] chars = line.toCharArray();
                    for (int tries = 0; tries < 100; tries++) {
                        int p = r.nextInt(chars.length);
                        if (chars[p] == ')') { chars[p] = '}'; break; }
                        if (chars[p] == ']') { chars[p] = ')'; break; }
                        if (chars[p] == '}') { chars[p] = ']'; break; }
                    }
                    line = new String(chars);
                }
                if (i == 8) line = line + "(";
                sb.append(line).append('\n');
            }
            w(s, 9, sb.toString());
        }
        w(s, 10, "3\n((((((((((\n))))))))))\n(((((())))))\n");
    }

    // ------------------------------------------------------------------ 3
    static void ledgerRangeSums() {
        String s = "ledger-range-sums";
        w(s, 1, "5 3\n3 -2 5 1 -4\n1 3\n2 5\n4 4\n");
        w(s, 2, "3 2\n1000000000 1000000000 1000000000\n1 3\n2 3\n");
        w(s, 3, "1 1\n-7\n1 1\n");
        w(s, 4, "4 4\n-1 -2 -3 -4\n1 4\n1 1\n4 4\n2 3\n");
        w(s, 5, "5 2\n0 0 0 0 0\n1 5\n3 3\n");
        {
            Random r = new Random(301);
            int n = 2000, q = 2000;
            long[] a = new long[n];
            for (int i = 0; i < n; i++) a[i] = (i % 2 == 0 ? -1 : 1) * between(r, 900_000_000, 1_000_000_000);
            StringBuilder sb = new StringBuilder(n + " " + q + "\n" + join(a) + "\n");
            for (int k = 0; k < q; k++) {
                int l = 1 + r.nextInt(n), rr = 1 + r.nextInt(n);
                sb.append(Math.min(l, rr)).append(' ').append(Math.max(l, rr)).append('\n');
            }
            w(s, 6, sb.toString());
        }
        {
            Random r = new Random(302);
            int n = 15000, q = 15000;
            long[] a = new long[n];
            for (int i = 0; i < n; i++) a[i] = between(r, -1_000_000, 1_000_000);
            StringBuilder sb = new StringBuilder(n + " " + q + "\n" + join(a) + "\n");
            for (int k = 0; k < q; k++) {
                int l = 1 + r.nextInt(n), rr = 1 + r.nextInt(n);
                if (k % 50 == 0) { l = 1; rr = n; }
                sb.append(Math.min(l, rr)).append(' ').append(Math.max(l, rr)).append('\n');
            }
            w(s, 7, sb.toString());
        }
        w(s, 8, "10 6\n5 -3 8 0 -1000000000 1000000000 7 -7 2 9\n1 10\n5 6\n5 5\n6 10\n2 2\n1 1\n");
    }

    // ------------------------------------------------------------------ 4
    static void signalPalindrome() {
        String s = "signal-palindrome";
        w(s, 1, "Was it a car, or a cat I saw?\n");
        w(s, 2, "Race a car\n");
        w(s, 3, "!!! ... ???\n");
        w(s, 4, "a\n");
        w(s, 5, "0P\n");
        w(s, 6, "Ab1 1bA\n");
        w(s, 7, "No 'x' in Nixon\n");
        String alnum = "abcdefghijklmnopqrstuvwxyz0123456789";
        String noise = " ,.!?-;:'\"()[]_@#";
        {   // long noisy palindrome
            Random r = new Random(401);
            StringBuilder half = new StringBuilder();
            for (int i = 0; i < 60_000; i++) half.append(alnum.charAt(r.nextInt(alnum.length())));
            String core = half.toString() + half.reverse();
            w(s, 8, decorate(core, r, noise, 200_000));
        }
        {   // long noisy near-palindrome: one mismatch near the middle
            Random r = new Random(402);
            StringBuilder half = new StringBuilder();
            for (int i = 0; i < 45_000; i++) half.append(alnum.charAt(r.nextInt(26)));
            String left = half.toString();
            char[] right = half.reverse().toString().toCharArray();
            right[3] = right[3] == 'a' ? 'b' : 'a';
            w(s, 9, decorate(left + new String(right), r, noise, 150_000));
        }
        w(s, 10, "   12321   \n");
    }

    static String decorate(String core, Random r, String noise, int targetLength) {
        StringBuilder sb = new StringBuilder(targetLength);
        int extra = targetLength - core.length();
        double p = extra / (double) (core.length() + extra);
        int i = 0;
        while (i < core.length()) {
            if (sb.length() < targetLength - (core.length() - i) && r.nextDouble() < p) {
                sb.append(noise.charAt(r.nextInt(noise.length())));
            } else {
                char c = core.charAt(i++);
                sb.append(r.nextBoolean() ? Character.toUpperCase(c) : c);
            }
        }
        return sb.toString().trim().isEmpty() ? "a" : sb.toString();
    }

    // ------------------------------------------------------------------ 5
    static void meetingConflictCheck() {
        String s = "meeting-conflict-check";
        w(s, 1, "3\n0 30\n5 10\n15 20\n");
        w(s, 2, "3\n7 10\n2 4\n10 12\n");
        w(s, 3, "1\n0 1000000000\n");
        w(s, 4, "2\n5 8\n5 8\n");
        w(s, 5, "3\n1 100\n20 30\n150 160\n");
        w(s, 6, "4\n9 10\n0 3\n6 9\n3 6\n");
        {   // many back-to-back meetings, shuffled: YES
            Random r = new Random(501);
            int n = 20000;
            int[] idx = new int[n];
            for (int i = 0; i < n; i++) idx[i] = i;
            shuffle(idx, r);
            StringBuilder sb = new StringBuilder(n + "\n");
            for (int i : idx) sb.append(10L * i).append(' ').append(10L * i + 1 + r.nextInt(10)).append('\n');
            w(s, 7, sb.toString());
        }
        {   // same, but one meeting overruns into the next by one minute: NO
            Random r = new Random(502);
            int n = 10000;
            int bad = 7000;
            int[] idx = new int[n];
            for (int i = 0; i < n; i++) idx[i] = i;
            shuffle(idx, r);
            StringBuilder sb = new StringBuilder(n + "\n");
            for (int i : idx) {
                long st = 10L * i;
                long en = i == bad ? st + 11 : st + 1 + r.nextInt(10);
                sb.append(st).append(' ').append(en).append('\n');
            }
            w(s, 8, sb.toString());
        }
        w(s, 9, "2\n0 1\n999999999 1000000000\n");
    }

    // ------------------------------------------------------------------ 6
    static void calmStreak() {
        String s = "calm-streak";
        w(s, 1, "7 2\neceebaa\n");
        w(s, 2, "6 1\naabbbc\n");
        w(s, 3, "1 1\nz\n");
        w(s, 4, "4 1\naabb\n");
        w(s, 5, "5 26\nabcde\n");
        w(s, 6, "10 3\nabcabcabcd\n");
        {
            Random r = new Random(601);
            int n = 200_000;
            StringBuilder sb = new StringBuilder(n);
            for (int i = 0; i < n; i++) sb.append((char) ('a' + r.nextInt(26)));
            w(s, 7, n + " 26\n" + sb + "\n");
        }
        {
            Random r = new Random(602);
            int n = 100_000;
            StringBuilder sb = new StringBuilder(n);
            for (int i = 0; i < n; i++) sb.append((char) ('a' + r.nextInt(5)));
            w(s, 8, n + " 3\n" + sb + "\n");
        }
        {   // long blocks so the best window is long
            Random r = new Random(603);
            int n = 60_000;
            StringBuilder sb = new StringBuilder(n);
            while (sb.length() < n) {
                char c = (char) ('a' + r.nextInt(6));
                int len = 1 + r.nextInt(1500);
                for (int i = 0; i < len && sb.length() < n; i++) sb.append(c);
            }
            w(s, 9, n + " 2\n" + sb + "\n");
        }
        {
            Random r = new Random(604);
            int n = 30_000;
            StringBuilder sb = new StringBuilder(n);
            while (sb.length() < n) {
                char c = (char) ('a' + r.nextInt(26));
                int len = 1 + r.nextInt(300);
                for (int i = 0; i < len && sb.length() < n; i++) sb.append(c);
            }
            w(s, 10, n + " 1\n" + sb + "\n");
        }
    }

    // ------------------------------------------------------------------ 7
    static void courierCapacity() {
        String s = "courier-capacity";
        w(s, 1, "10 5\n1 2 3 4 5 6 7 8 9 10\n");
        w(s, 2, "5 3\n3 2 2 4 1\n");
        w(s, 3, "1 1\n7\n");
        w(s, 4, "6 6\n4 9 2 7 1 3\n");
        w(s, 5, "6 1\n4 9 2 7 1 3\n");
        w(s, 6, "5 2\n10000 1 1 1 1\n");
        w(s, 7, "8 3\n5 5 5 5 5 5 5 5\n");
        {
            Random r = new Random(701);
            int n = 50_000;
            int[] w = new int[n];
            for (int i = 0; i < n; i++) w[i] = 1 + r.nextInt(10_000);
            w(s, 8, n + " 13\n" + join(w) + "\n");
        }
        {
            Random r = new Random(702);
            int n = 20_000;
            int[] w = new int[n];
            for (int i = 0; i < n; i++) w[i] = 1 + r.nextInt(10_000);
            w(s, 9, n + " 1\n" + join(w) + "\n");
        }
        {
            Random r = new Random(703);
            int n = 10_000;
            int[] w = new int[n];
            for (int i = 0; i < n; i++) w[i] = 1 + r.nextInt(10_000);
            w(s, 10, n + " " + (n - 1) + "\n" + join(w) + "\n");
        }
    }

    // ------------------------------------------------------------------ 8
    static List<String> vocabulary(Random r, int size) {
        Set<String> words = new LinkedHashSet<>();
        while (words.size() < size) {
            int len = 1 + r.nextInt(6);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < len; i++) sb.append((char) ('a' + r.nextInt(26)));
            words.add(sb.toString());
        }
        return new ArrayList<>(words);
    }

    static void trendingHashtags() {
        String s = "trending-hashtags";
        w(s, 1, "8 2\njava spring java kafka redis kafka java docker\n");
        w(s, 2, "5 3\nb a c a b\n");
        w(s, 3, "4 1\nzz zz zz zz\n");
        w(s, 4, "6 6\nf e d c b a\n");
        w(s, 5, "7 2\nab a abc a ab abc b\n");
        w(s, 6, "11 3\nyy xx ww vv zz yy xx ww vv zz q\n");
        {   // Zipf-like distribution, many tags per line
            Random r = new Random(801);
            List<String> vocab = vocabulary(r, 3000);
            double[] cumulative = new double[vocab.size()];
            double total = 0;
            for (int i = 0; i < vocab.size(); i++) {
                total += 1.0 / Math.pow(i + 1, 1.07);
                cumulative[i] = total;
            }
            int n = 50_000;
            StringBuilder sb = new StringBuilder(n + " 10\n");
            for (int i = 0; i < n; i++) {
                double x = r.nextDouble() * total;
                int lo = 0, hi = vocab.size() - 1;
                while (lo < hi) {
                    int mid = (lo + hi) >>> 1;
                    if (cumulative[mid] < x) lo = mid + 1; else hi = mid;
                }
                sb.append(vocab.get(lo)).append(i % 20 == 19 ? '\n' : ' ');
            }
            w(s, 7, sb.toString().trim() + "\n");
        }
        {   // many distinct tags: rescanning the list per tag is ~10^9 comparisons
            Random r = new Random(802);
            List<String> vocab = vocabulary(r, 30_000);
            int n = 50_000;
            StringBuilder body = new StringBuilder();
            for (int i = 0; i < n; i++) {
                String word = vocab.get(r.nextInt(vocab.size()));
                body.append(word).append(i % 25 == 24 ? '\n' : ' ');
            }
            w(s, 8, n + " 100\n" + body.toString().trim() + "\n");
        }
        {   // uniform over a small vocabulary, k = number of distinct tags (everything printed)
            Random r = new Random(803);
            List<String> vocab = vocabulary(r, 500);
            int n = 5_000;
            Set<String> used = new java.util.HashSet<>();
            StringBuilder body = new StringBuilder();
            for (int i = 0; i < n; i++) {
                String word = vocab.get(r.nextInt(vocab.size()));
                used.add(word);
                body.append(word).append(i % 25 == 24 ? '\n' : ' ');
            }
            w(s, 11, n + " " + used.size() + "\n" + body.toString().trim() + "\n");
        }
        w(s, 9, "1 1\nsolo\n");
        w(s, 10, "6 2\nzeta alpha zeta alpha beta beta\n");
    }

    // ------------------------------------------------------------------ 9
    static void meetingRoomsNeeded() {
        String s = "meeting-rooms-needed";
        w(s, 1, "3\n0 30\n5 10\n15 20\n");
        w(s, 2, "4\n1 5\n5 9\n9 12\n2 3\n");
        w(s, 3, "1\n4 8\n");
        w(s, 4, "5\n1 10\n1 10\n1 10\n1 10\n1 10\n");
        w(s, 5, "4\n0 100\n10 20\n30 40\n50 60\n");
        w(s, 6, "5\n4 5\n0 1\n3 4\n1 2\n2 3\n");
        {
            Random r = new Random(901);
            int n = 38_000;
            StringBuilder sb = new StringBuilder(n + "\n");
            for (int i = 0; i < n; i++) {
                int st = r.nextInt(9500);
                int en = st + 1 + r.nextInt(500);
                sb.append(st).append(' ').append(en).append('\n');
            }
            w(s, 7, sb.toString());
        }
        {   // every meeting contains minute 5000
            Random r = new Random(902);
            int n = 15_000;
            StringBuilder sb = new StringBuilder(n + "\n");
            for (int i = 0; i < n; i++) {
                int st = r.nextInt(5000);
                int en = 5001 + r.nextInt(5000);
                sb.append(st).append(' ').append(en).append('\n');
            }
            w(s, 8, sb.toString());
        }
        w(s, 9, "3\n0 1000000000\n0 1\n999999999 1000000000\n");
    }

    // ------------------------------------------------------------------ 10
    static void archipelagoSurvey() {
        String s = "archipelago-survey";
        w(s, 1, "4 5\n##..#\n#...#\n..#..\n.....\n");
        w(s, 2, "2 2\n..\n..\n");
        w(s, 3, "1 1\n#\n");
        w(s, 4, "3 3\n#.#\n.#.\n#.#\n");
        {
            Random r = new Random(1001);
            StringBuilder row = new StringBuilder();
            for (int i = 0; i < 1000; i++) row.append(r.nextInt(3) == 0 ? '.' : '#');
            w(s, 5, "1 1000\n" + row + "\n");
        }
        {
            StringBuilder sb = new StringBuilder("200 200\n");
            String full = "#".repeat(200);
            for (int i = 0; i < 200; i++) sb.append(full).append('\n');
            w(s, 6, sb.toString());
        }
        {
            StringBuilder sb = new StringBuilder("200 200\n");
            for (int i = 0; i < 200; i++) {
                for (int j = 0; j < 200; j++) sb.append((i + j) % 2 == 0 ? '#' : '.');
                sb.append('\n');
            }
            w(s, 7, sb.toString());
        }
        {   // one snake-shaped island covering half the grid (breaks recursive DFS)
            int n = 500;
            StringBuilder sb = new StringBuilder(n + " " + n + "\n");
            for (int i = 0; i < n; i++) {
                if (i % 2 == 0) {
                    sb.append("#".repeat(n));
                } else if (i % 4 == 1) {
                    sb.append(".".repeat(n - 1)).append('#');
                } else {
                    sb.append('#').append(".".repeat(n - 1));
                }
                sb.append('\n');
            }
            w(s, 8, sb.toString());
        }
        {
            Random r = new Random(1002);
            int n = 500;
            StringBuilder sb = new StringBuilder(n + " " + n + "\n");
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) sb.append(r.nextDouble() < 0.55 ? '#' : '.');
                sb.append('\n');
            }
            w(s, 9, sb.toString());
        }
        {
            Random r = new Random(1003);
            StringBuilder sb = new StringBuilder("1000 1\n");
            for (int i = 0; i < 1000; i++) sb.append(r.nextInt(4) == 0 ? '.' : '#').append('\n');
            w(s, 10, sb.toString());
        }
    }

    // ------------------------------------------------------------------ 11
    static void exactBudgetBundles() {
        String s = "exact-budget-bundles";
        w(s, 1, "7 8\n10 1 2 7 6 1 5\n");
        w(s, 2, "4 4\n2 2 2 3\n");
        w(s, 3, "3 1\n2 3 4\n");
        w(s, 4, "1 5\n5\n");
        {
            int[] p = new int[30];
            java.util.Arrays.fill(p, 5);
            w(s, 5, "30 50\n" + join(p) + "\n");
        }
        {
            int[] p = new int[30];
            for (int i = 0; i < 30; i++) p[i] = 30 - i;
            w(s, 6, "30 30\n" + join(p) + "\n");
        }
        {
            Random r = new Random(1101);
            int[] p = new int[30];
            for (int i = 0; i < 30; i++) p[i] = 20 + r.nextInt(81);
            w(s, 7, "30 200\n" + join(p) + "\n");
        }
        {
            Random r = new Random(1102);
            int[] p = new int[30];
            for (int i = 0; i < 30; i++) p[i] = 1 + r.nextInt(12);
            w(s, 8, "30 25\n" + join(p) + "\n");
        }
        w(s, 9, "5 200\n100 100 100 100 100\n");
        w(s, 10, "4 200\n1 2 3 4\n");
    }

    // ------------------------------------------------------------------ 12
    static void waysToMakeChange() {
        String s = "ways-to-make-change";
        w(s, 1, "3 5\n1 2 5\n");
        w(s, 2, "1 3\n2\n");
        w(s, 3, "2 0\n3 7\n");
        w(s, 4, "1 100000\n1\n");
        {
            int[] c = new int[100];
            for (int i = 0; i < 100; i++) c[i] = 100 - i;
            w(s, 5, "100 100000\n" + join(c) + "\n");
        }
        {
            Random r = new Random(1201);
            Set<Integer> coins = new LinkedHashSet<>();
            while (coins.size() < 50) coins.add(1 + r.nextInt(100_000));
            int[] c = coins.stream().mapToInt(Integer::intValue).toArray();
            w(s, 6, "50 100000\n" + join(c) + "\n");
        }
        w(s, 7, "3 4\n5 6 7\n");
        w(s, 8, "4 10\n2 5 3 6\n");
        w(s, 9, "5 99991\n7 13 29 101 997\n");
        w(s, 10, "1 1\n1\n");
    }

    // ------------------------------------------------------------------ 13
    static void liveLatencyMedian() {
        String s = "live-latency-median";
        w(s, 1, "5\n5 15 1 3 8\n");
        w(s, 2, "4\n2 -3 4 -1\n");
        w(s, 3, "1\n-1000000000\n");
        w(s, 4, "6\n7 7 7 7 7 7\n");
        w(s, 5, "4\n1000000000 999999999 -1000000000 1000000000\n");
        w(s, 6, "8\n1 2 3 4 5 6 7 8\n");
        {
            Random r = new Random(1301);
            int n = 30_000;
            long[] x = new long[n];
            for (int i = 0; i < n; i++) x[i] = between(r, -10_000, 10_000);
            w(s, 7, n + "\n" + join(x) + "\n");
        }
        {   // n = 10^5 non-increasing single digits: every insertion into a sorted array shifts almost
            // everything (O(n^2) moves), while the file stays small
            int n = 100_000;
            long[] x = new long[n];
            for (int i = 0; i < n; i++) x[i] = 9 - (i / 10_000);
            w(s, 8, n + "\n" + join(x) + "\n");
        }
        {
            Random r = new Random(1303);
            int n = 1000;
            long[] x = new long[n];
            for (int i = 0; i < n; i++) x[i] = between(r, -1_000_000_000, 1_000_000_000);
            w(s, 9, n + "\n" + join(x) + "\n");
        }
    }

    // ------------------------------------------------------------------ 14
    static void skylineBillboard() {
        String s = "skyline-billboard";
        w(s, 1, "6\n2 1 5 6 2 3\n");
        w(s, 2, "5\n1000000000 1000000000 1000000000 1 7\n");
        w(s, 3, "1\n0\n");
        w(s, 4, "1\n42\n");
        w(s, 5, "5\n0 0 0 0 0\n");
        w(s, 6, "7\n6 2 5 4 5 1 6\n");
        w(s, 7, "5\n5 4 3 2 1\n");
        {   // n = 10^5 with small heights keeps the file small but makes all-pairs O(n^2) time out
            Random r = new Random(1401);
            int n = 100_000;
            long[] h = new long[n];
            for (int i = 0; i < n; i++) h[i] = r.nextInt(100);
            w(s, 8, n + "\n" + join(h) + "\n");
        }
        {   // non-decreasing: quadratic for expand-from-each-bar solutions
            int n = 100_000;
            long[] h = new long[n];
            for (int i = 0; i < n; i++) h[i] = 1 + i / 1100;
            w(s, 9, n + "\n" + join(h) + "\n");
        }
        {
            int n = 2000;
            long[] h = new long[n];
            java.util.Arrays.fill(h, 1_000_000_000L);
            h[1000] = 999_999_999L;
            w(s, 10, n + "\n" + join(h) + "\n");
        }
    }

    // ------------------------------------------------------------------ 15
    static String randomWord(Random r, int len, int alphabet) {
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append((char) ('a' + r.nextInt(alphabet)));
        return sb.toString();
    }

    static void typoDistance() {
        String s = "typo-distance";
        w(s, 1, "interview\ninterval\n");
        w(s, 2, "a\nzzz\n");
        w(s, 3, "abc\nabc\n");
        w(s, 4, "abcdef\nazced\n");
        w(s, 5, "x\ny\n");
        {
            Random r = new Random(1501);
            w(s, 6, randomWord(r, 5000, 26) + "\n" + randomWord(r, 5000, 26) + "\n");
        }
        {
            Random r = new Random(1502);
            w(s, 7, randomWord(r, 5000, 2) + "\n" + randomWord(r, 4000, 2) + "\n");
        }
        {   // B is A with 30 random edits
            Random r = new Random(1503);
            String a = randomWord(r, 5000, 26);
            StringBuilder b = new StringBuilder(a);
            for (int k = 0; k < 30; k++) {
                int p = r.nextInt(b.length());
                switch (r.nextInt(3)) {
                    case 0 -> b.insert(p, (char) ('a' + r.nextInt(26)));
                    case 1 -> b.deleteCharAt(p);
                    default -> b.setCharAt(p, (char) ('a' + r.nextInt(26)));
                }
            }
            w(s, 8, a + "\n" + b + "\n");
        }
        w(s, 9, "a".repeat(5000) + "\nb\n");
        {
            Random r = new Random(1504);
            String a = randomWord(r, 3000, 26);
            w(s, 10, a + "\n" + a + randomWord(r, 2000, 26) + "\n");
        }
        {
            Random r = new Random(1505);
            String a = randomWord(r, 4000, 26);
            w(s, 11, a + "\n" + new StringBuilder(a).reverse() + "\n");
        }
    }

    // ------------------------------------------------------------------ 16
    /** Writes a tree given by creation order: parentInOrder[k] = creation index of k's parent (k >= 1). */
    static String treeInput(long[] valueInOrder, int[] parentInOrder, Random r) {
        int n = valueInOrder.length;
        // label[k] = employee number of the k-th created node; node 0 (root) must be employee 1
        int[] label = new int[n];
        int[] rest = new int[n - 1];
        for (int i = 0; i < n - 1; i++) rest[i] = i + 2;
        shuffle(rest, r);
        label[0] = 1;
        for (int k = 1; k < n; k++) label[k] = rest[k - 1];
        long[] a = new long[n + 1];
        int[] p = new int[n + 1];
        for (int k = 0; k < n; k++) {
            a[label[k]] = valueInOrder[k];
            if (k > 0) p[label[k]] = label[parentInOrder[k]];
        }
        StringBuilder sb = new StringBuilder();
        sb.append(n).append('\n');
        for (int i = 1; i <= n; i++) {
            if (i > 1) sb.append(' ');
            sb.append(a[i]);
        }
        sb.append('\n');
        for (int i = 2; i <= n; i++) {
            if (i > 2) sb.append(' ');
            sb.append(p[i]);
        }
        sb.append('\n');
        return sb.toString();
    }

    static void nightShiftRoster() {
        String s = "night-shift-roster";
        w(s, 1, "5\n3 2 1 10 1\n1 1 2 2\n");
        w(s, 2, "3\n5 6 5\n1 2\n");
        w(s, 3, "1\n42\n\n");
        w(s, 4, "10\n100 1 1 1 1 1 1 1 1 1\n1 1 1 1 1 1 1 1 1\n");
        w(s, 5, "6\n3 1 1 1 1 1\n1 1 1 1 1\n");
        w(s, 6, "8\n0 0 0 0 0 0 0 0\n1 1 2 2 3 5 6\n");
        {   // deep chain with shuffled labels
            Random r = new Random(1601);
            int n = 30_000;
            long[] v = new long[n];
            int[] par = new int[n];
            for (int k = 0; k < n; k++) {
                v[k] = r.nextInt(10_001);
                par[k] = k - 1;
            }
            w(s, 7, treeInput(v, par, r));
        }
        {   // random recursive tree with shuffled labels
            Random r = new Random(1602);
            int n = 15_000;
            long[] v = new long[n];
            int[] par = new int[n];
            for (int k = 0; k < n; k++) {
                v[k] = r.nextInt(10_001);
                par[k] = k == 0 ? -1 : r.nextInt(k);
            }
            w(s, 8, treeInput(v, par, r));
        }
        {   // complete binary tree
            Random r = new Random(1603);
            int n = 1000;
            long[] v = new long[n];
            int[] par = new int[n];
            for (int k = 0; k < n; k++) {
                v[k] = r.nextInt(10_001);
                par[k] = (k - 1) / 2;
            }
            w(s, 9, treeInput(v, par, r));
        }
        // chain 1 -> 4 -> 2 -> 5 -> 3 where managers have larger numbers than reports
        w(s, 10, "5\n4 9 7 1 8\n4 5 1 2\n");
    }
}
