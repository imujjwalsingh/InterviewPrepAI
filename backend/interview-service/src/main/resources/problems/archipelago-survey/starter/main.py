import sys


def solve(r, c, grid):
    """grid is a list of r strings ('#' = land, '.' = water).
    Return (number_of_islands, largest_island_size)."""
    # TODO: implement your solution here
    return (0, 0)


def main():
    data = sys.stdin.read().split()
    r, c = int(data[0]), int(data[1])
    grid = data[2:2 + r]
    islands, largest = solve(r, c, grid)
    print(islands, largest)


if __name__ == "__main__":
    main()
