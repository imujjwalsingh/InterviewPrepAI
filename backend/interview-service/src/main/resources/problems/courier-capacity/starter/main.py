import sys


def solve(n, d, w):
    """w holds the parcel weights in queue order. Return the minimum van capacity to finish within d days."""
    # TODO: implement your solution here
    return 0


def main():
    data = sys.stdin.buffer.read().split()
    n, d = int(data[0]), int(data[1])
    w = [int(x) for x in data[2:2 + n]]
    print(solve(n, d, w))


if __name__ == "__main__":
    main()
