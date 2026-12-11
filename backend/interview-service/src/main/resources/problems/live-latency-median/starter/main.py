import sys


def solve(n, x):
    """Return a list where element i is the median of x[0..i]."""
    # TODO: implement your solution here
    return [0.0] * n


def main():
    data = sys.stdin.buffer.read().split()
    n = int(data[0])
    x = [int(v) for v in data[1:1 + n]]
    print("\n".join(f"{m:.1f}" for m in solve(n, x)))


if __name__ == "__main__":
    main()
