import sys


def solve(n, a, manager):
    """Employees are 1..n. a[i] is the alertness of employee i (a[0] unused).
    manager[i] is the direct manager of employee i for i >= 2 (manager[0] and manager[1] unused).
    Return the maximum total alertness of a valid night-shift roster."""
    # TODO: implement your solution here
    return 0


def main():
    data = sys.stdin.buffer.read().split()
    n = int(data[0])
    a = [0] + [int(x) for x in data[1:1 + n]]
    manager = [0, 0] + [int(x) for x in data[1 + n:1 + n + (n - 1)]]
    print(solve(n, a, manager))


if __name__ == "__main__":
    main()
