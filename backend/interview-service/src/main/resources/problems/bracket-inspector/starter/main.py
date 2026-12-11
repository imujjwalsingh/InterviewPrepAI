import sys


def solve(s):
    """Return True if every bracket in s is properly matched and nested (letters are ignored)."""
    # TODO: implement your solution here
    return False


def main():
    lines = sys.stdin.read().split("\n")
    t = int(lines[0])
    out = []
    for k in range(1, t + 1):
        out.append("YES" if solve(lines[k].strip()) else "NO")
    print("\n".join(out))


if __name__ == "__main__":
    main()
