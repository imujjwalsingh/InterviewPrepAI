import sys


def solve(n, target, a):
    """a is 0-based. Return (i, j), 1-based with i < j and a[i-1] + a[j-1] == target,
    using the smallest j and then the smallest i, or (-1, -1) if there is no such pair."""
    # TODO: implement your solution here
    return (-1, -1)


def main():
    data = sys.stdin.buffer.read().split()
    n, target = int(data[0]), int(data[1])
    a = [int(x) for x in data[2:2 + n]]
    i, j = solve(n, target, a)
    print(i, j)


if __name__ == "__main__":
    main()
