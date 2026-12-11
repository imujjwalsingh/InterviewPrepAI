An SRE dashboard receives API latency measurements one at a time. Averages are skewed by outliers, so after **every** new measurement the dashboard shows the **median** of all measurements received so far.

For an odd count the median is the middle value in sorted order. For an even count it is the average of the two middle values, which can end in `.5`.

## Input format
- The first line contains an integer `n`.
- The second line contains `n` integers `x[1..n]`, the measurements in arrival order. Measurements are relative deviations, so they can be negative.

## Output format
Print `n` lines; line `i` contains the median of `x[1..i]`.

Any numeric format works, as long as each answer is within `10^-6` absolute or relative error: `4`, `4.0` and `4.000000` are all accepted for 4, and `2.5` for two and a half.

## Example walkthrough
In the first sample the medians are `5` (just `[5]`), `10` (average of 5 and 15), `5` (from `[1, 5, 15]`), `4` (average of 3 and 5) and `5`.
