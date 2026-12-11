import sys


def solve(n, budget, prices):
    """Return every distinct bundle whose prices sum to exactly budget.
    Each bundle is a list of prices in non-decreasing order; bundles may be in any order."""
    # TODO: implement your solution here
    return []


def main():
    data = sys.stdin.buffer.read().split()
    n, budget = int(data[0]), int(data[1])
    prices = [int(x) for x in data[2:2 + n]]
    bundles = solve(n, budget, prices)
    lines = [str(len(bundles))] + [" ".join(str(p) for p in bundle) for bundle in bundles]
    print("\n".join(lines))


if __name__ == "__main__":
    main()
