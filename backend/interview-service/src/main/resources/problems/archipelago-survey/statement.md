A survey satellite sends back a black-and-white image of an archipelago as an `r × c` grid. Each cell is either land (`#`) or water (`.`). Two land cells belong to the same island if you can walk from one to the other through land cells, moving only **up, down, left or right**. Diagonal steps do not count.

Report how many islands the image contains and how many cells the largest island has.

## Input format
- The first line contains two integers `r` and `c`.
- Each of the next `r` lines contains a string of exactly `c` characters, each `#` or `.`.

## Output format
Print two integers: the number of islands and the size of the largest island. If there is no land at all, print `0 0`.

## Example walkthrough
The first sample has three islands: one of 3 cells in the top-left corner, one of 2 cells along the right edge, and a single cell in the middle. The answer is `3 3`.
