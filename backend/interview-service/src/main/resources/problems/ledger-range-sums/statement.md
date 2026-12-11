An accountant keeps a ledger of daily balance changes for `n` consecutive days. A change can be positive (income) or negative (expense). Auditors keep asking the same kind of question: *"What was the total change from day `l` to day `r`, inclusive?"*

Answer all `q` questions.

## Input format
- The first line contains two integers `n` and `q`.
- The second line contains `n` integers `a[1..n]`, the change on each day.
- Each of the next `q` lines contains two integers `l` and `r`.

## Output format
For each question print the total `a[l] + a[l+1] + ... + a[r]` on its own line.

## Example walkthrough
In the first sample the changes are `3 -2 5 1 -4`. Days 1 to 3 total `3 - 2 + 5 = 6`, days 2 to 5 total `0`, and day 4 alone is `1`.
