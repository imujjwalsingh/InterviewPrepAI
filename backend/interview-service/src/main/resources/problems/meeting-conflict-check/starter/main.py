import sys


def solve(n, meetings):
    """meetings is a list of (s, e) half-open intervals [s, e). Return True if no two overlap."""
    # TODO: implement your solution here
    return False


def main():
    data = sys.stdin.buffer.read().split()
    n = int(data[0])
    meetings = [(int(data[1 + 2 * i]), int(data[2 + 2 * i])) for i in range(n)]
    print("YES" if solve(n, meetings) else "NO")


if __name__ == "__main__":
    main()
