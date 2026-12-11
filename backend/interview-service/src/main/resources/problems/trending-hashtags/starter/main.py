import sys


def solve(n, k, tags):
    """Return the top k tags in ranking order as (tag, count) pairs
    (more uses first; equal counts in dictionary order)."""
    # TODO: implement your solution here
    return []


def main():
    data = sys.stdin.read().split()
    n, k = int(data[0]), int(data[1])
    tags = data[2:2 + n]
    print("\n".join(f"{tag} {count}" for tag, count in solve(n, k, tags)))


if __name__ == "__main__":
    main()
