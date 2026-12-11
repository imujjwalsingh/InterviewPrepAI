A gadget shop wants to suggest gift bundles that cost **exactly** a customer's budget `B`. The shop lists `n` gadgets with their prices; different gadgets can share a price. A bundle contains each gadget at most once.

Two bundles count as the same if their sorted lists of prices are identical. For example, with prices `1 1 2`, choosing the first `1` and the `2` gives the same bundle as choosing the second `1` and the `2`.

List every distinct bundle whose prices add up to exactly `B`.

## Input format
- The first line contains two integers `n` and `B`.
- The second line contains `n` integers `p[1..n]`, the prices.

## Output format
- On the first line print `M`, the number of distinct bundles.
- Then print `M` lines, one bundle per line, with its prices in non-decreasing order separated by single spaces.

The bundle lines may appear **in any order**. If there is no bundle, print just `0`.

## Example walkthrough
In the first sample the prices are `10 1 2 7 6 1 5` and `B = 8`. The distinct bundles are `1 1 6`, `1 2 5`, `1 7` and `2 6`, so `M = 4`.
