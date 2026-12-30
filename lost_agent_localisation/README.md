# Lost Agent Localisation

A robot is placed somewhere on a known map but doesn't know where. It works out its position by moving around and comparing what its sensor sees with the map. Written in **C++**.

## Sensors

![LiDAR sensor on the left, kernel sensor on the right](docs/sensors.png)

- **LiDAR** (left) sees up to *n* cells in each of the four directions, until it hits a wall.
- **Kernel** (right) sees an *n* × *n* square around the robot, including cells behind walls.

## How it works

1. For every free cell on the map, compute a 64-bit hash of what the robot would see there, and group cells with the same hash.
2. Hash what the robot sees now. All cells with that hash are possible positions.
3. Move with depth-first search. After each step, discard starting positions that don't match the new view.
4. Stop when one starting position is left, or when several remain that the search can't tell apart.

## Results

Measured on a 417 × 288 map. The robot found the correct position in every run.

| Sensor | Range *n* | Steps |
|---|---|---|
| LiDAR | 3 | 22 |
| LiDAR | 7 | 14 |
| LiDAR | 10 | 5 |
| LiDAR | unlimited | 3 |
| Kernel | 3 | 21 |
| Kernel | 5 | 20 |
| Kernel | 7 | 17 |

With enough range, LiDAR needs far fewer steps than the kernel, even though the kernel sees through walls. The full [report](zprava.pdf) is in Czech.

## Running it

```bash
make run
```

This finds the robot on `data/map5.txt`. The map, starting position and sensor are set in [`src/main.cpp`](src/main.cpp). To watch the search on the map, build with `make clean && make PRINT=true run`.
