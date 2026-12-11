A seismograph records one reading per second. Each reading is classified into one of 26 vibration bands, logged as a lowercase letter `a`–`z`. Geologists call a contiguous stretch of the log **calm** if it contains at most `k` different bands.

Find the longest calm stretch. If several calm stretches have the same maximal length, report the one that starts earliest.

## Input format
- The first line contains two integers `n` and `k`.
- The second line contains the log: a string of `n` lowercase letters.

## Output format
Print two integers: the length of the longest calm stretch and its 1-based starting position.

## Example walkthrough
In the first sample `k = 2` and the log is `eceebaa`. The stretch `ecee` (positions 1 to 4) uses only bands `e` and `c` and has length 4. No calm stretch is longer, so the answer is `4 1`.
