Your calendar assistant has just imported `n` meetings for one very busy engineering manager. Each meeting occupies the half-open time interval `[s, e)`: it starts at minute `s` and is over by minute `e`. Two meetings conflict if they share any moment in time, so a meeting that ends at minute 10 does **not** conflict with one that starts at minute 10.

The meetings are not listed in any particular order. Can the manager attend all of them?

## Input format
- The first line contains an integer `n`.
- Each of the next `n` lines contains two integers `s` and `e`.

## Output format
Print `YES` if no two meetings conflict, otherwise print `NO`.

## Example walkthrough
In the first sample the meeting `[0, 30)` overlaps both `[5, 10)` and `[15, 20)`, so the answer is `NO`.
