# Keep One-click only on the drawn line, not with a margin

The walk from the Blood mine to the Dark Altar reloads the scene once, and One-click survives only if that reload fires on or south of the last safe row (y 3879). We wanted it to fire 3 rows further south, so a player a tile or two off the drawn line still keeps One-click. The ridge makes that impossible at every Agility tier. From the mine's loaded area, the reload fires on crossing x 1727 heading west (x 1719 after a login at the north runestone), and the rock blocks every row south of 3879 there (3878 at x 1719). So the Routes hug the ridge's south wall, and every tier is relog-hint-only: a player who strays north of the line loses One-click and is shown where to relog. `OneClickRouteTest` lists the tiers and holds each reload against the wall. See [#60](https://github.com/JamsRepos/zeah-rc-helper/issues/60); check the geometry with `./gradlew collisionMap`.

## Considered options

- **Going round the ridge to the south**: 467 tiles instead of 84–166, and its reload at (1686, 3880) loses the altar anyway.
- **Moving the reload earlier with a detour**: the only earlier reload that keeps the altar fires on the south edge, so the walk would first dip 25–40 rows south of the mine.
