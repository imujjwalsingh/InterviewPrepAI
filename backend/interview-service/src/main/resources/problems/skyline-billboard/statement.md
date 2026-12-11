A city sells advertising space on its skyline. Seen from the river, the skyline is a row of `n` adjacent buildings, each exactly 1 unit wide, where building `i` has height `h[i]`.

A billboard is an axis-aligned rectangle that rests on the ground and must lie completely within the buildings' silhouette. It may span several adjacent buildings, but it cannot be taller than any building it covers. Buildings of height 0 are empty lots.

Find the largest possible billboard area.

## Input format
- The first line contains an integer `n`.
- The second line contains `n` integers `h[1..n]`.

## Output format
Print the maximum area as a single integer.

## Example walkthrough
In the first sample the heights are `2 1 5 6 2 3`. The best billboard covers the buildings of heights 5 and 6 at height 5, for an area of `5 × 2 = 10`.
