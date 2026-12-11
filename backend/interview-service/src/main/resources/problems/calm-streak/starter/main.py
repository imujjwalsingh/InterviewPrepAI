import sys


def solve(n, k, log):
    """Return (length, start) of the longest stretch of log with at most k distinct letters.
    start is 1-based and the earliest start wins ties."""
    # TODO: implement your solution here
    return (0, 1)


def main():
    data = sys.stdin.read().split()
    n, k = int(data[0]), int(data[1])
    log = data[2]
    length, start = solve(n, k, log)
    print(length, start)


if __name__ == "__main__":
    main()
