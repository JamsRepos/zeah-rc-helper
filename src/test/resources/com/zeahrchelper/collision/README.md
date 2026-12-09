# Collision data (test scope only)

These 12 files are the region entries `25_59` … `28_61` (x 1600–1855, y 3776–3967), copied unchanged from
`src/main/resources/collision-map.zip` in [Shortest Path](https://github.com/Skretzo/shortest-path) at commit
[`a640a09`](https://github.com/Skretzo/shortest-path/tree/a640a09690a1a0f1056a5d7065fb4ab62db1d9db).
Shortest Path is BSD-2 licensed; its licence text is in `LICENSE-shortest-path`, copied unchanged.

Only `RouteGenerator` and the Route tests read them, through `CollisionData`. They are never shipped in the plugin jar:
the plugin ships only the generated `routes.json`.

Each file is the raw bytes of a `java.util.BitSet`, four flags per tile, at bit
`(plane * 64 * 64 + localY * 64 + localX) * 4 + flag`. Flag 0 = north edge open, flag 1 = east edge open,
flags 2 and 3 = wall edges (unused here).

## Updating

After a game update changes collision in the area:

1. Download `collision-map.zip` from a newer Shortest Path commit and copy the same 12 entries here.
2. Update the commit in this file and `RouteGenerator.SOURCE`.
3. Run `./gradlew generateRoutes` and commit the new `routes.json`.
