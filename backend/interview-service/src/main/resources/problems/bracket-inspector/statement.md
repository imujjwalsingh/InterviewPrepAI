A configuration linter at your company rejects files whose brackets are not properly nested. Each line of a file can contain round `()`, square `[]` and curly `{}` brackets mixed with lowercase letters. Letters do not matter to the linter.

A line is **balanced** if every closing bracket matches the most recent still-open bracket of the same type, and no bracket is left open at the end of the line. A line with no brackets at all is balanced.

Check every line.

## Input format
- The first line contains an integer `t`, the number of lines to check.
- Each of the next `t` lines contains one non-empty string.

## Output format
For each line print `YES` if it is balanced and `NO` otherwise, one answer per line.

## Example walkthrough
In the first sample, `(a[b]{c})` closes every bracket in the reverse order it was opened, so it is balanced. In `([)]` the `)` arrives while `[` is the most recent open bracket, so the line is rejected.
