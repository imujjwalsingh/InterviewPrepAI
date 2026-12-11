A company runs a skeleton crew overnight. It has `n` employees numbered `1..n`. Employee 1 is the CEO, and every other employee `i` reports directly to one manager `p[i]`. The reporting lines form a single hierarchy (a tree) with the CEO at the top. Manager numbers are arbitrary: a manager can have a larger number than the people who report to them.

Each employee has an alertness score `a[i]`. HR's only rule for the night shift is that **an employee and their direct manager may not both be on it**, since nobody wants to be supervised at 3 a.m.

Choose a set of employees for the night shift that follows the rule and has the largest possible total alertness.

## Input format
- The first line contains an integer `n`.
- The second line contains `n` integers `a[1..n]`.
- The third line contains `n - 1` integers `p[2], p[3], ..., p[n]`, the direct manager of employees `2..n`. When `n = 1` this line is empty.

## Output format
Print the maximum total alertness.

## Example walkthrough
In the first sample, employees 2 and 3 report to the CEO, and employees 4 and 5 report to employee 2. Choosing the CEO (3), employee 4 (10) and employee 5 (1) breaks no rule and gives `14`, the best possible total.
