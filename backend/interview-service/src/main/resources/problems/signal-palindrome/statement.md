A deep-space beacon is supposed to transmit messages that read the same forwards and backwards. Interference sprinkles the received text with spaces and punctuation, and randomly changes letters to upper or lower case.

Decide whether a received message is a palindrome once you **ignore every character that is not an ASCII letter or digit** and **ignore letter case**. A message with no letters or digits at all counts as a palindrome.

## Input format
A single line containing the message `S`. It may contain spaces.

## Output format
Print `YES` if the cleaned message is a palindrome and `NO` otherwise.

## Example walkthrough
In the first sample, keeping only letters and digits and lower-casing them gives `wasitacaroracatisaw`, which reads the same in both directions, so the answer is `YES`.
