A warehouse robot can lift exactly two crates at a time, and its lift only engages when the combined weight equals the rated load **exactly**. The crates stand in a row and are numbered from 1 to `n`. Some crates are helium-filled, so a weight can be negative.

Find two different crates whose weights add up to the target load.

If several pairs work, choose the pair whose **second** crate `j` is as small as possible; among those, choose the smallest first crate `i`.

## Input format
- The first line contains two integers `n` and `target`.
- The second line contains `n` integers `a[1..n]`, the crate weights.

## Output format
Print two integers `i j` (1-based, `i < j`) with `a[i] + a[j] = target`, chosen by the rule above. If no such pair exists, print `-1 -1`.

## Example walkthrough
In the first sample, crates 1 and 2 weigh 2 and 7, which add up to the target 9, and no pair can end at an earlier crate, so the answer is `1 2`.
