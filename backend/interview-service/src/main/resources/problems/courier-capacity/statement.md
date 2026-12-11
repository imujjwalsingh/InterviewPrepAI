A courier company has `n` parcels waiting in a queue, and the queue order cannot change. Every morning a single van loads parcels **from the front of the queue**, one after another, as long as the total weight loaded that day does not exceed the van's capacity `C`. The van then delivers them and the next day starts with the next parcel in the queue.

All parcels must be delivered within `d` days. Find the smallest integer capacity `C` for which that is possible.

## Input format
- The first line contains two integers `n` and `d`.
- The second line contains `n` integers `w[1..n]`, the parcel weights in queue order.

## Output format
Print the minimum capacity `C`.

## Example walkthrough
In the first sample the weights are `1 2 ... 10` and `d = 5`. With capacity 15 the days are `1–5`, `6–7`, `8`, `9`, `10`: five days. With capacity 14 six days are needed, so the answer is `15`.
