A vending machine stocks `n` different coin denominations and never runs out of any of them. Before a firmware update, the engineers want to know in how many different ways the machine could pay out exactly `A` cents.

Two payouts are the same if they use the same number of coins of every denomination; the order in which coins drop out does not matter. Paying `A = 0` is possible in exactly one way: give nothing.

The number of ways can be enormous, so print it **modulo 1 000 000 007**.

## Input format
- The first line contains two integers `n` and `A`.
- The second line contains `n` distinct integers `c[1..n]`, the denominations.

## Output format
Print the number of ways to pay exactly `A`, modulo `1 000 000 007`.

## Example walkthrough
In the first sample the denominations are `1 2 5` and `A = 5`. The payouts are `5`, `2+2+1`, `2+1+1+1` and `1+1+1+1+1`, so the answer is `4`.
