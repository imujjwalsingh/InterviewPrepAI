import sys

MOD = 1_000_000_007


def solve(n, amount, coins):
    """Return the number of ways to pay exactly amount with unlimited coins, modulo MOD."""
    # TODO: implement your solution here
    return 0


def main():
    data = sys.stdin.buffer.read().split()
    n, amount = int(data[0]), int(data[1])
    coins = [int(x) for x in data[2:2 + n]]
    print(solve(n, amount, coins))


if __name__ == "__main__":
    main()
