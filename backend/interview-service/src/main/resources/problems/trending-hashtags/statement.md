A developer community forum wants a "Trending now" widget. You are given the tags of the last `n` posts, in the order they were posted. A tag is a word of lowercase letters (the `#` is already stripped).

Show the `k` most used tags. Rank them by how many times they were used, highest first. When two tags were used equally often, the one that comes first in dictionary order ranks higher.

## Input format
- The first line contains two integers `n` and `k`.
- The following lines contain the `n` tags, separated by spaces and/or line breaks.

## Output format
Print `k` lines. Each line contains a tag and its number of uses, separated by a space, in ranking order.

## Example walkthrough
In the first sample `java` appears 3 times and `kafka` twice, and every other tag appears once, so the top two are `java 3` and `kafka 2`.
