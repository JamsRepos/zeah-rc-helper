# Draw precomputed Routes, not live pathfinding

The client only knows collision for the loaded 104x104 scene. Live scene A* therefore cut the path off at the scene edge, cached empty results, and recalculated whenever the scene or target object changed: the path vanished, stopped partway and flickered. Shortest Path avoids this with a bundled world collision map, but it uses every shortcut you qualify for and ignores the rotation's rules.

We chose fixed Routes, one per Leg, Agility tier and runestone. A test-scope generator produces them offline from Shortest Path's BSD-2 collision data, and they are committed as a plugin resource. At runtime, only a short live Join to the Route is computed. A Route can't be cut off, vanish or change shape, and tests can prove properties such as "Blood Legs keep the Blood Altar loaded". The cost: when a game update changes the area, the Routes must be generated again by hand.

We also removed the Shortest Path provider option: with complete Routes it no longer adds anything, and its line differed from ours by design. See [Which pathing approach should the plugin use?](https://github.com/JamsRepos/zeah-rc-helper/issues/23).

## Considered options

- **Hardening the scene A***: off-scene parts stay straight-line guesses that redraw on every scene load.
- **Live world A* over a shipped collision map**: complete, but it still recalculates, and it ships the map.
- **Asking Shortest Path for the route**: only works when Shortest Path is installed, and it can't enforce the rotation's shortcut rules.
