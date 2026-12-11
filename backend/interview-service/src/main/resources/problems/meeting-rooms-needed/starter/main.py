import sys


def solve(n, meetings):
    """meetings is a list of (s, e) half-open intervals [s, e). Return the minimum number of rooms."""
    # TODO: implement your solution here
    return 0


def main():
    data = sys.stdin.buffer.read().split()
    n = int(data[0])
    meetings = [(int(data[1 + 2 * i]), int(data[2 + 2 * i])) for i in range(n)]
    print(solve(n, meetings))


if __name__ == "__main__":
    main()
