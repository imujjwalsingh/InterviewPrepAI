import sys


def solve(n, h):
    """h[i] is the height of building i (0-based). Return the largest billboard area."""
    # TODO: implement your solution here
    return 0


def main():
    data = sys.stdin.buffer.read().split()
    n = int(data[0])
    h = [int(x) for x in data[1:1 + n]]
    print(solve(n, h))


if __name__ == "__main__":
    main()
