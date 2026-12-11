package com.interviewprep.interview.problem.service;

import com.interviewprep.contract.Language;

/** Fallback starter code when a problem has none for the session's language. */
public final class StarterTemplates {

    private static final String JAVA = """
            import java.io.*;
            import java.util.*;

            public class Main {
                public static void main(String[] args) throws IOException {
                    BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
                    // Read the input as described in "Input format", then print the answer to stdout.
                }
            }
            """;

    private static final String PYTHON = """
            import sys


            def main() -> None:
                data = sys.stdin.read().split()
                # Parse the input as described in "Input format", then print the answer.


            if __name__ == "__main__":
                main()
            """;

    private StarterTemplates() {
    }

    public static String defaultFor(Language language) {
        return switch (language) {
            case JAVA -> JAVA;
            case PYTHON -> PYTHON;
        };
    }
}
