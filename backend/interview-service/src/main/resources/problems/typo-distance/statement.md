A search engine's "Did you mean…?" feature ranks suggestions by how many keystrokes it would take to turn what the user typed into a dictionary word. A keystroke is one of three single-character edits:

- **insert** one character anywhere,
- **delete** one character,
- **replace** one character with another.

Given the typed word `A` and a dictionary word `B`, find the minimum number of edits that turns `A` into `B`.

## Input format
- The first line contains the string `A`.
- The second line contains the string `B`.

## Output format
Print the minimum number of edits.

## Example walkthrough
In the first sample, `interview` becomes `interval` in 3 edits: keep `interv`, replace `i` with `a`, replace `e` with `l`, and delete `w`.
