import sys


def solve(s):
    """Return True if s is a palindrome when only letters and digits count and case is ignored."""
    # TODO: implement your solution here
    return False


def main():
    s = sys.stdin.readline().rstrip("\r\n")
    print("YES" if solve(s) else "NO")


if __name__ == "__main__":
    main()
