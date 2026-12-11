import sys


def solve(n, a, queries):
    """a is 0-based (a[0] is day 1). queries is a list of (l, r), 1-based and inclusive.
    Return a list with the answer for every query, in order."""
    # TODO: implement your solution here
    return [0] * len(queries)


def main():
    data = sys.stdin.buffer.read().split()
    n, q = int(data[0]), int(data[1])
    a = [int(x) for x in data[2:2 + n]]
    rest = data[2 + n:]
    queries = [(int(rest[2 * k]), int(rest[2 * k + 1])) for k in range(q)]
    print("\n".join(str(x) for x in solve(n, a, queries)))


if __name__ == "__main__":
    main()
