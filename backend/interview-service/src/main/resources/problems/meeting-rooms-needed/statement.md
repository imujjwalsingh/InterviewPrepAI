The office manager of a fast-growing startup has collected tomorrow's `n` meeting requests. Each request occupies the half-open time interval `[s, e)`. A room can host one meeting at a time, and it can be reused immediately: a meeting ending at minute 10 and another starting at minute 10 may share a room.

What is the minimum number of meeting rooms needed so that every meeting can take place at its requested time?

## Input format
- The first line contains an integer `n`.
- Each of the next `n` lines contains two integers `s` and `e`.

## Output format
Print the minimum number of rooms.

## Example walkthrough
In the first sample, `[0, 30)` overlaps both `[5, 10)` and `[15, 20)`, but those two don't overlap each other. Two rooms are enough: one for `[0, 30)` and one shared by the other two meetings.
