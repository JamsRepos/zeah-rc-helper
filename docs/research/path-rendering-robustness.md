# Path rendering robustness: how established plugins draw routes that never break

Research for [#19](https://github.com/JamsRepos/zeah-rc-helper/issues/19). Robustness is the top priority.

**Question.** How do established RuneLite plugins that draw walking paths keep a route stable and complete? This covers drawing beyond the loaded scene, avoiding flicker and recalculation while walking, handling scene reloads, and modelling transports. The note then compares that with our scene-local A* and Shortest Path bridge, and weighs hand-authored fixed routes.

**User-reported symptoms**
- **S1.** The path vanishes or stops partway.
- **S2.** It flickers or recalculates while walking.
- **S3.** It differs when the Shortest Path provider is selected.
- **S4.** Our lines only cover the loaded scene, while Shortest Path draws all the way to the altar.
- **S5.** The minimap line is drawn outside the minimap circle, over the orbs and side-panel buttons (added on the issue).

## Sources (pinned commits)

- Shortest Path (Skretzo), commit [`a640a09`](https://github.com/Skretzo/shortest-path/tree/a640a09690a1a0f1056a5d7065fb4ab62db1d9db), abbreviated **SP** below.
- Quest Helper (Zoinkwiz), commit [`077d235`](https://github.com/Zoinkwiz/quest-helper/tree/077d2357b4bdecf3ac7960d8ae8f02e277e4954f), abbreviated **QH** below.
- RuneLite API, commit [`e3559b5`](https://github.com/runelite/runelite/tree/e3559b5471ed13fe1e884ada3b15fc49de5dad89), abbreviated **RL** below.
- Our code at `f43b3ac` (master).

Link prefixes used below:
`SP/` = `https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/`,
`QH/` = `https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/`,
`RL/` = `https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/`.

---

## 1. RuneLite API facts that constrain everything

- **A tile outside the scene has no `LocalPoint`.** `LocalPoint.fromWorld(WorldView, …)` returns `null` when the tile is outside the world view (`WorldPoint.isInScene`, which checks `baseX..baseX+sizeX`). It also returns `null` when the tile is on another plane. Sources: [RL/…/coords/LocalPoint.java#L78-L114](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/coords/LocalPoint.java#L78-L114) and [WorldPoint.java#L147-L156](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/coords/WorldPoint.java#L147-L156). The scene is `Constants.SCENE_SIZE = 104` tiles square ([Constants.java#L73](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/Constants.java#L73)).
- **Collision is scene-only.** `WorldView.getCollisionMaps()` returns flags only for the loaded scene ([WorldView.java#L82-L88](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/WorldView.java#L82-L88)). The client has no API for collision outside the scene. Any plugin that routes beyond the scene ships its own collision data.
- **The minimap projection is distance-gated, not scene-gated.** `Perspective.localToMinimap(client, point, distance)` only checks `dx²+dy² < distance²` against the camera-focus entity ([Perspective.java#L540-L577](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/Perspective.java#L540-L577)). A hand-built `LocalPoint` for an off-scene tile therefore projects fine. The default overload uses about 20 tiles (`r = 20 << LOCAL_COORD_BITS`, [#L519-L527](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/Perspective.java#L519-L527)).
- **The 3D floor can only be drawn for in-scene tiles.** `localToCanvas` needs tile heights from the scene. So no plugin draws floor lines beyond the scene. They can only clip the line at the scene edge.

**Takeaway for S4.** Shortest Path does not draw *floor or minimap* beyond the scene either (see 2.3). What it has is a **complete route**. Every in-scene tile of that route is present the moment it enters the scene, so the line seems to run "all the way". Our route is *truncated at the scene edge* when it is computed, and nothing extends it when the scene moves.

---

## 2. Shortest Path (Skretzo)

### 2.1 World-coordinate routing over a bundled global collision map

- SP ships `collision-map.zip`, one compressed entry per 64×64 region, and loads it at start-up with `SplitFlagMap.fromResources()` ([SP/…/pathfinder/SplitFlagMap.java#L90-L121](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/pathfinder/SplitFlagMap.java#L90-L121)). The file is generated from the game cache by separate tooling and must not be hand-edited ([SP/CONTRIBUTING.md#L45-L56](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/CONTRIBUTING.md#L45-L56), [#L135-L137](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/CONTRIBUTING.md#L135-L137)).
- **The search never touches `WorldView` collision.** So scene reloads cannot truncate or invalidate a route.
- The Arceuus RC loop (x 1650–1836, y 3810–3908; see `ZeahRcArea` bounds) spans regions `25..28 × 59..61`. In the zip those 12 entries are about 2–8 KB each, roughly 50 KB in total. *(Measured from `unzip -l` on the pinned commit.)*
- **Licence.** SP is BSD-2 ([SP/LICENSE](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/LICENSE)), the same as ours. We already cite its shortcut table in `AgilityShortcut.java`.

### 2.2 Recalculation policy: recompute only on deviation, keep the old route meanwhile

- **Search runs off the client thread.** It goes on a single-worker executor ([SP/…/scheduler/PathScheduler.java#L166](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/PathScheduler.java#L166)). Each restart cancels the previous search.
- **No blank frame on recalculation.** When a restart heads to the *same targets*, the old path stays on screen until the new one is ready: `if (ends.equals(previousTargets)) aStar.showUntilDone(previousPath)` ([PathScheduler.java#L152-L156](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/PathScheduler.java#L152-L156)). A provisional path is also never treated as "off route" ([#L269-L279](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/PathScheduler.java#L269-L279)).
- **The off-route check is the only automatic trigger.** Once per tick, the player must be within `recalculateDistance` (default **10**) of *some* tile on the path. Otherwise SP restarts from the player's position, or cancels if `cancelInstead` is set. It skips the check while the player is animating or busy, because "shortcuts can move the player through tiles omitted from the route" ([RefreshCoordinator.java#L299-L356](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/RefreshCoordinator.java#L299-L356); `inAction` = `getAnimation() != -1 || VarbitID.BUSY`, [ShortestPathPlugin.java#L385-L386](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/ShortestPathPlugin.java#L385-L386); defaults in [ShortestPathConfig.java#L96-L120](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/ShortestPathConfig.java#L96-L120)).
- **It auto-clears near the target.** Within `finishDistance` (default **5**) of a target, SP clears the path (`setTarget(UNDEFINED)`, [RefreshCoordinator.java#L327-L334](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/RefreshCoordinator.java#L327-L334)). `finishDistance` is **not** among the keys a plugin message may override ([SP/docs/Cross-plugin-communication.md, "Setting overrides"](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/docs/Cross-plugin-communication.md#setting-overrides)).
- **Other restarts come from events, not polling.** Config changes, spellbook, spirit trees, sailing, and a login transition each trigger a restart (same file). A scene load on its own triggers nothing, because nothing about the route depends on the scene.
- **Path colour reflects state.** It shows the "calculating" colour while `!isDone()` and the "unreachable" colour when the path ends more than `unreachableTargetDistanceThreshold` from the target ([PathRenderState.java#L85-L146](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/PathRenderState.java#L85-L146)).

### 2.3 Rendering

- **The path is per-tile.** Each `PathStep` is one tile, except transport edges. The floor "Lines" style draws one short segment per consecutive pair and silently skips a segment if either end has no `LocalPoint` or canvas point ([PathTileOverlay.java#L94-L108](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/overlay/PathTileOverlay.java#L94-L108), [#L303-L337](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/overlay/PathTileOverlay.java#L303-L337)). **Because segments are one tile long, dropping out-of-scene segments costs at most a tile at the scene edge.** Nothing visible "stops partway".
- **SP's world-to-local conversion returns `null` outside the scene** ([WorldPointUtil.java#L502-L520](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/WorldPointUtil.java#L502-L520)). So the minimap draws one tile-sized rectangle per *in-scene* path tile, clipped to the minimap shape ([PathMinimapOverlay.java#L59-L113](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/overlay/PathMinimapOverlay.java#L59-L113)).
- **The world map is the only view that shows the whole route.** It projects world points straight to the map widget ([PathMapOverlay.java#L150-L200](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/overlay/PathMapOverlay.java#L150-L200)).

### 2.4 Transports

- **Shortcuts are data rows.** Each row of `transports/*.tsv` is an edge `origin → destination` with skill, item, varbit and quest requirements and a duration. The Arceuus RC shortcuts are rows 358, 405–406, 624–625 and 676 of [agility_shortcuts.tsv](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/resources/transports/agility_shortcuts.tsv#L358):
  - 49 boulder: 1776,3884 → 1776,3880, one-way.
  - 52 rocks: 1769,3849 ↔ 1774,3849.
  - 69 rocks: 1761,3872 ↔ 1761,3874.
  - 73 rocks: 1742,3854 → 1752,3854, one-way.

  These match our `AgilityShortcut` enum exactly. **SP, however, enables every shortcut the player qualifies for at every step.** It has no notion of our per-step rules (`AgilityShortcut.enabled(agility, step, player, mode, atMine)`).

### 2.5 Cross-plugin API (what our bridge talks to)

Source: [SP/docs/Cross-plugin-communication.md](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/docs/Cross-plugin-communication.md), handler [PluginMessageHandler.java#L96-L127](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/api/PluginMessageHandler.java#L96-L127).

- **`path`.** `start` defaults to the player's location when omitted ([#L170-L185](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/api/PluginMessageHandler.java#L170-L185)). Every `path` with a target calls `targetRequest` → `restart` ([RefreshCoordinator.java#L363-L368](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/RefreshCoordinator.java#L363-L368)), so **every post is a full re-search**. A `path` message does *not* set `startPointSet`, so SP's own off-route recalculation stays active for plugin-posted paths (`startPointSet = true` only in `setStart`, [PathScheduler.java#L566-L573](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/scheduler/PathScheduler.java#L566-L573)).
- **`target` may be a collection.** One search then finds whichever target is cheapest to reach.
- **`query` → `result`** finds a path **without showing it**. It returns `path: List<WorldPoint>`, `reached`, `cost`, `transports` and `reason`. It runs on the same engine and thread as shown paths. A new shown path cancels pending queries.

---

## 3. Quest Helper (Zoinkwiz)

QH uses two separate mechanisms.

### 3.1 Hand-authored world-point polylines (`linePoints`)

- **Authored per step.** Steps carry `@Setter List<WorldPoint> linePoints` (and an optional separate `worldLinePoints` for the world map) ([QH/…/steps/DetailedQuestStep.java#L129-L133](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/DetailedQuestStep.java#L129-L133)). Quest authors hard-code them per step, for example `enterTemple.setLinePoints(Arrays.asList(…))` in Regicide and `goDownToChasm.setLinePoints(path)` in Contact (`gh search code setLinePoints --repo Zoinkwiz/quest-helper`).
- **No pathfinding at all.** QH never recomputes these lines. They cannot flicker, and they are the same for every player.
- **Floor drawing.** `WorldLines.drawLinesOnWorld` converts each vertex with `QuestPerspective.getLocalPointsFromWorldPointInInstance` ([QuestPerspective.java#L150-L163](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/tools/QuestPerspective.java#L150-L163)). That returns an empty list for out-of-scene tiles. The method also contains code to clip a segment to the scene border (`MAX_LP = 13056`, i.e. 102 tiles × 128) when one end is outside. **But in the current code that clipping is unreachable.** The `if (startPoints.isEmpty() || destinationPoints.isEmpty()) continue;` guard runs first ([WorldLines.java#L161-L258](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/overlay/WorldLines.java#L161-L258), guard at L175). QH therefore *intended* edge clipping. In practice it drops any segment with an off-scene end, which is the same failure our floor overlay has (see 4.2).
- **Minimap drawing** uses `localToMinimap(client, lp, 10000000)`, effectively no distance cap, and clips the drawn `Line2D` to the minimap widget's bounds ([WorldLines.java#L60-L105](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/overlay/WorldLines.java#L60-L105); `DirectionArrow.drawLine` sets the clip, [DirectionArrow.java#L283-L291](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/overlay/DirectionArrow.java#L283-L291)). **So long segments are drawn and clipped by the widget, not discarded by a distance test.** (It still needs both ends in scene, for the same `getLocalPoints…` reason.)
- **World map drawing** projects world points directly, so the whole polyline is visible ([WorldLines.java#L45-L58](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/overlay/WorldLines.java#L45-L58)).

### 3.2 Delegating to Shortest Path

- **QH delegates only when a step has no `linePoints`** and the user enabled `useShortestPath`.
- **It posts once, at step start.** `setShortestPath()` posts one `path` message with `start = player` and `target = definedPoint` ([DetailedQuestStep.java#L987-L1016](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/DetailedQuestStep.java#L987-L1016)), called from `startUp` ([#L229-L238](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/DetailedQuestStep.java#L229-L238)). **It never re-posts while walking.** It relies on SP's own off-route logic, and `clear`s on step shutdown.
- **Hand-authored lines take precedence over SP** (`isLineDrawn()` short-circuits).

---

## 4. Our implementation, against the symptoms

### 4.1 Routing (`Pathfinder`, `RcPathRouter`, `RotationHelper`)

| # | Mechanism (our code) | Consequence | Symptom |
|---|---|---|---|
| R1 | A* runs on `WorldView.getCollisionMaps()` only ([Pathfinder.java#L47-L62](../../src/main/java/com/zeahrchelper/Pathfinder.java#L47-L62)). An off-scene goal is replaced by `clampToScene`, the last in-scene tile on the straight line to the goal ([#L70-L79](../../src/main/java/com/zeahrchelper/Pathfinder.java#L70-L79), [#L161-L194](../../src/main/java/com/zeahrchelper/Pathfinder.java#L161-L194)). | The route ends at the scene edge, and the edge point is on a straight line that ignores terrain. | S1, S4 |
| R2 | The cache is reused while the player stays within `PATH_DRIFT_TILES = 6` of the cached path ([RcPathRouter.java#L62-L70](../../src/main/java/com/zeahrchelper/RcPathRouter.java#L62-L70), [#L388-L410](../../src/main/java/com/zeahrchelper/RcPathRouter.java#L388-L410)). Nothing invalidates a *clamped* path when the scene rebuilds. | After the scene moves, the drawn route still ends at the *old* edge. It shortens as you walk until fewer than 2 points remain, and only then recomputes. | **S1 ("stops partway")** |
| R3 | `nearestWalkable` falls back to the blocked tile itself after a 6-tile ring search ([Pathfinder.java#L319-L345](../../src/main/java/com/zeahrchelper/Pathfinder.java#L319-L345), L344). The search stops at `MAX_NODES = 6000` (L19, L105), about 55% of the 104×104 scene, and returns empty on failure (L144-L147). | Clamped goals on rock or water, or long detours (the west Blood route around the ridge), produce an **empty** path. | S1 |
| R4 | An empty result is cached (L99-L103). The `cachedPath.size() > 1` check then fails on every later tick, so A* reruns every tick, and every failure draws nothing. | The path stays gone, with a re-search each tick. | S1, S2 |
| R5 | The cache key includes `end` ([RcPathRouter.java#L62](../../src/main/java/com/zeahrchelper/RcPathRouter.java#L62)). `end` is `destination.getWorldLocation()` when the object is tracked, and otherwise a constant fallback ([RotationHelper.java#L341-L385](../../src/main/java/com/zeahrchelper/RotationHelper.java#L341-L385)). `SceneTracker.reset()` runs on every `LOADING` ([ZeahRcHelperPlugin.java#L229-L234](../../src/main/java/com/zeahrchelper/ZeahRcHelperPlugin.java#L229-L234)). `chooseRunestone()` flips North/South and returns `null` while mining ([SceneTracker.java#L159-L185](../../src/main/java/com/zeahrchelper/SceneTracker.java#L159-L185)). | Each scene load, object spawn or runestone flip changes `end`, so the cache misses and the route is recomputed. The new route can take a visibly different line. | **S2** |
| R6 | Waypoint approaches (`SOUL_APPROACH`, `BLOOD_APPROACH`) already draw *straight* world-point segments to off-scene waypoints ([RcPathRouter.java#L289-L300](../../src/main/java/com/zeahrchelper/RcPathRouter.java#L289-L300)). | This is a partial Quest-Helper-style fixed route. It only applies to two legs, and its in-scene legs are still live A*. | (mitigates S4) |
| R7 | All routing runs synchronously on the client thread from `onGameTick`. | It is fine at 6000 nodes, but it is why the cap exists. | — |

### 4.2 Rendering (`NextClickOverlay`, `PathMinimapOverlay`)

- **Our paths are simplified before drawing.** `Pathfinder.simplify` keeps only turn points, so straight runs become a single segment many tiles long.
- **Floor: whole segments vanish.** `NextClickOverlay.renderPath` skips a *vertex* whose `LocalPoint` or canvas point is `null` and starts a new sub-path (`pendingGap`, [NextClickOverlay.java#L128-L156](../../src/main/java/com/zeahrchelper/overlay/NextClickOverlay.java#L128-L156)). With simplified paths, one off-scene or off-screen vertex removes a long segment, not one tile. SP avoids this because its segments are one tile long (2.3). The canvas-`null` case also fires for tiles behind the camera, which can blank a segment as the camera turns. **Contributes to S1 and S4.**
- **Minimap: off-scene projection already works, long segments drop.** `PathMinimapOverlay.toMinimap` already extrapolates a `LocalPoint` for off-scene tiles from the player's local position, which is correct per the RL API (section 1) and something SP and QH do not do. But it calls `localToMinimap(…, MINIMAP_RANGE = 6400)`, a 50-tile cap, and drops vertices beyond it ([PathMinimapOverlay.java#L29](../../src/main/java/com/zeahrchelper/overlay/PathMinimapOverlay.java#L29), [#L134-L157](../../src/main/java/com/zeahrchelper/overlay/PathMinimapOverlay.java#L134-L157)). The fix is QH's: use an effectively unlimited range and clip the `Path2D` to the minimap widget or clip shape. **That draws every segment to the edge of the minimap.** Today the minimap can only show what the router produced, and R1/R2 truncate that.

### 4.2a Minimap line drawn outside the minimap circle (symptom S5)

**Symptom (reported on #19).** Our minimap path is drawn outside the minimap circle, over the orbs and the side-panel buttons.

**What our overlay does wrong.**
- **It never sets a clip.** `PathMinimapOverlay.render` builds a `Path2D` of minimap canvas points and calls `graphics.draw(line)` with no `graphics.setClip(...)` ([PathMinimapOverlay.java#L67-L132](../../src/main/java/com/zeahrchelper/overlay/PathMinimapOverlay.java#L67-L132)). It sits on `OverlayLayer.ABOVE_WIDGETS` (L41), so anything outside the minimap is painted over the orbs, compass and side panel.
- **Its range is larger than the visible minimap.** The only bound is `localToMinimap(..., MINIMAP_RANGE = 6400)`, which is 50 tiles (6400 / 128). The visible minimap radius is about 20 tiles at default zoom (`Perspective.localToMinimap` default overload, [RL Perspective.java#L519-L527](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/Perspective.java#L519-L527)). Vertices 20–50 tiles away therefore project to canvas points well outside the circle.
- **Line segments make it worse than dots would.** A segment to an out-of-circle vertex is drawn all the way there. The projection itself is fine (section 1); only the missing clip is wrong.

**How Shortest Path does it.**
- **It clips to the exact minimap shape.** `PathMinimapOverlay.render` gets `geometry.getMinimapClipArea()`, returns early if it is `null` (minimap widget missing or hidden), and otherwise calls `graphics.setClip(minimapClipArea)` before drawing ([SP/…/overlay/PathMinimapOverlay.java#L66-L76](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/overlay/PathMinimapOverlay.java#L66-L76)).
- **`WidgetGeometry.getMinimapClipArea()`** ([SP/…/widgets/WidgetGeometry.java#L236-L360](https://github.com/Skretzo/shortest-path/blob/a640a09690a1a0f1056a5d7065fb4ab62db1d9db/src/main/java/shortestpath/widgets/WidgetGeometry.java#L236-L360)) works in three steps:
  1. **Pick the minimap draw widget for the current layout:**
     - `InterfaceID.Toplevel.MINIMAP` (fixed);
     - `InterfaceID.ToplevelOsrsStretch.MINIMAP` (resizable classic);
     - `InterfaceID.ToplevelPreEoc.MINIMAP` (resizable modern, when `VarbitID.RESIZABLE_STONE_ARRANGEMENT == 1`).
  2. **Turn the client's minimap mask sprite into a `Polygon`.** It uses `SpriteID.FIXED_MAP_MASK` or `SpriteID.RESIZE_MAP_MASK` via `SpriteManager.getSprite`, traces the non-background pixels row by row (`bufferedImageToPolygon`), and offsets the result by the widget's bounds. That is the exact non-circular minimap outline, so lines never cross the orbs. The polygon is cached and rebuilt when the widget bounds change.
  3. **Fall back to an `Ellipse2D` of the widget bounds** while the sprite is not yet loaded (`getMinimapClipAreaSimple`).
- **SP draws one tile-sized rectangle per path tile,** with antialiasing off, inside that clip.

**How Quest Helper does it.**
- **It clips to the widget rectangle only.** `createMinimapLines` projects with an effectively unlimited range (`10000000`), finds the minimap widget (`ToplevelOsrsStretch.MINIMAP`, then `ToplevelPreEoc.MINIMAP`, then `Toplevel.MINIMAP`) and passes `minimapWidget.getBounds()` to `DirectionArrow.drawLine`, which calls `graphics.setClip(bounds)` ([QH WorldLines.java#L86-L103](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/overlay/WorldLines.java#L86-L103), [DirectionArrow.java#L283-L291](https://github.com/Zoinkwiz/quest-helper/blob/077d2357b4bdecf3ac7960d8ae8f02e277e4954f/src/main/java/com/questhelper/steps/overlay/DirectionArrow.java#L283-L291)).
- **Rectangle corners can still spill.** A rectangle clip is better than none, but the corners of the rectangle still overlap the orbs in some layouts. It also does not pick the widget by the stone-arrangement varbit, which SP does.

**Fix for us** (applies under every option in section 5):
1. **Resolve the minimap widget like SP's `getMinimapDrawWidget()`.** Use gameval `InterfaceID` constants per AGENTS.md. Skip drawing when the widget is `null` or `isHidden()`.
2. **Build the clip shape.** Preferably build the sprite-mask polygon from `SpriteID.FIXED_MAP_MASK` or `RESIZE_MAP_MASK`, cached per widget bounds. At minimum use `new Ellipse2D.Double(bounds…)`.
3. **Clip and restore.** Save `graphics.getClip()`, call `graphics.setClip(shape)` (or `graphics.clip(shape)` to intersect), draw, then restore the old clip.
4. **Remove the range cap.** With the clip in place, `MINIMAP_RANGE` can be uncapped as in QH. Long segments then run cleanly to the minimap edge instead of being cut short by the 50-tile cap (section 4.2).

### 4.3 Shortest Path bridge (`ShortestPathBridge`)

| # | Mechanism | Consequence | Symptom |
|---|---|---|---|
| B1 | Re-posts `path` with `start = player` every `REFRESH_TICKS = 5` ([ShortestPathBridge.java#L41](../../src/main/java/com/zeahrchelper/ShortestPathBridge.java#L41), [#L89-L111](../../src/main/java/com/zeahrchelper/ShortestPathBridge.java#L89-L111)). | Each post is a full SP re-search (2.5). `showUntilDone` keeps the old line drawn, and we mask the calculating colour. But every 3 s SP may pick a different equal-cost line. SP already recalculates on deviation by itself, because plugin paths do not set `startPointSet`. **The periodic re-post is redundant churn.** QH posts once. | S2 |
| B2 | SP clears its path within `finishDistance` (default 5) of the target (2.2). Our bridge does not notice, and re-posts 5 ticks later. | Near the mine or altars the SP line appears and disappears every 5 ticks. | **S2** |
| B3 | Targets differ from our own path's `end`: `MINE_STAND`, `DARK_ALTAR` and the altar constants versus the object tile or `DARK_APPROACH` ([RotationHelper.java#L271-L301](../../src/main/java/com/zeahrchelper/RotationHelper.java#L271-L301)). SP also enables every qualifying shortcut and has no `DARK_APPROACH`, `BLOOD_APPROACH` or `SOUL_APPROACH` legs. | The route differs from ours by design. SP does not know the rotation's constraints (one-way scramble choice per step, keeping the Blood Altar loaded). | **S3** |
| B4 | SP routes on its global collision map. | Its route is complete beyond the scene, so it always "reaches the altar". | explains S4 |

---

## 5. Options and the failure modes each removes

Legend: **removes** means the failure mode can no longer happen by construction. **Mitigates** means it gets rarer.

### Option A: Harden the scene-local A* (smallest change)

What it involves:
- Never replace a non-empty cached path with an empty one. On failure, keep the last good path.
- Key the cache on a *stable* per-step goal constant (`ZeahRcArea` tile), not `destination.getWorldLocation()`.
- When the cached path was clamped, mark it `truncated`, and recompute on the first tick after a scene load (`GameStateChanged LOGGED_IN`) instead of waiting for it to run out.
- Return `null` instead of a blocked tile from `nearestWalkable`, and fall back to the straight-line edge point.
- Append a straight world-point "continuation" from the clamped end to the real goal, as R6 already does.
- Render the *unsimplified* path, or densify segments to one tile, on the floor overlay.
- Uncap minimap range and clip to the minimap.

| | |
|---|---|
| Removes | R4 (empty path, re-search every tick); R5 flicker from goal-key churn; floor and minimap segment drop-out |
| Mitigates | R2 (stale truncated path, now refreshed on scene load); R3 (cap or unreachable goals) |
| Leaves | Off-scene parts are straight-line guesses that redraw when the scene moves. The route can change shape at each scene load. SP still differs (S3). |

### Option B: Bundle a small collision map and route in world coordinates (SP's model, local)

What it involves:
- Ship the 12 Arceuus region entries from SP's BSD-2 `collision-map.zip` (about 50 KB) as a plugin resource, with attribution, read with the same `SplitFlagMap` format. Alternatively, generate them with [shortest-path-tooling](https://github.com/osrs-pathfinding/shortest-path-tooling).
- Run our A* over world coordinates within the `ZeahRcArea` bounds, with our own per-step shortcut rules.
- Compute once per (step, agility, mode) leg and recompute only on deviation (SP's rule: more than about 10 tiles from any path tile, skipped while animating).
- Move the search off the client thread, or keep it bounded since the area is only about 187×99 tiles.

| | |
|---|---|
| Removes | R1, R2, R3 (scene-edge truncation, scene-reload dependence, node cap); S4 (route complete to the altar); flicker from scene loads |
| Mitigates | S3 (same collision data as SP, but our own transport rules, so the routes are close and deliberately not identical) |
| Leaves | Collision data can go stale after a game update to this area (rare; regenerate). The data needs a resource-loading path. Reading a bundled resource is allowed, as SP does it; this is not dynamic code loading. More code to own. |

### Option C: Hand-authored fixed routes between the rotation's fixed waypoints, plus a short live join (QH's model)

What it involves:
- The rotation has a small, fixed set of legs: mine ↔ Dark Altar, Dark Altar → Blood or Soul Altar, altar → mine (chisel corridor), each with agility variants (<49, 49, 52, 69, 73).
- Author each leg as a world-point polyline, as `BLOOD_APPROACH` and `SOUL_APPROACH` already are, or better, as a densified per-tile list.
- At runtime, project the player onto the leg (`firstRemainingWaypoint` and `projectOntoSegment` already exist), draw from that point onward, and use live A* only for a short **join** from the player to the nearest route point. That join is a few tiles, always in scene, so it never hits the cap.
- When the player is more than about 10 tiles off the route, show only the join, or fall back to Option A or B.

| | |
|---|---|
| Removes | R1–R5 for the route body (no pathfinding, so no truncation, caps, cache-key churn or scene dependence); S2 (the line is identical every trip); S4 (the route is world coordinates end to end, and the minimap/world map can draw all of it) |
| Mitigates | S1 (only the join can fail, and failure then shows the fixed route without a join, not nothing) |
| Leaves | Authoring and upkeep per agility tier. Routes are only as good as their capture, and a game update that moves a path needs a re-capture. Players who walk a different line see the join snapping to the nearest route point. S3 unchanged. |

**Option B can generate C's data offline.** Run the world-coordinate A* once per leg and tier in a unit test or dev tool and commit the output. That gives exact per-tile routes without hand capture, and a test can flag when regenerated data drifts.

### Option D: Use Shortest Path as a route oracle (`query`), draw it ourselves

What it involves:
- When SP is installed, send `query` once per leg (target = our stable stand tile), then cache the returned `List<WorldPoint>` and `transports`.
- Draw it with our own overlays, so styles, colours and next-click logic match.
- Re-query only on deviation. Pass rotation constraints as *intermediate targets per leg*, for example query to `DARK_APPROACH` and then to the Blood Altar.

| | |
|---|---|
| Removes | R1–R3 (complete route); S3 (one renderer and one set of targets whichever provider is selected); B1, B2 (no shown SP path, so no SP auto-clear or re-search churn) |
| Mitigates | S2 |
| Leaves | Only works with SP installed; the fallback is still needed. Results are asynchronous. SP still enables all qualifying shortcuts, so per-step shortcut rules cannot be enforced, only steered with intermediate targets. Couples us to SP's message contract, which is documented and stable but external. |

### Option E: Fix the existing SP bridge (independent of A–D, cheap)

What it involves:
- Post `path` **once per target change**, omitting `start` so it defaults to the player. Drop the `REFRESH_TICKS` re-post and let SP's own off-route recalculation handle deviation, as QH does.
- Do not re-post while the player is within 5 tiles of the posted target, since SP has cleared it (B2).
- Optionally override `recalculateDistance` to tune deviation sensitivity.
- To get closer to our routes, post the same intermediate stand tiles we use (`DARK_APPROACH`, approach waypoints) as successive targets.

| | |
|---|---|
| Removes | B1 (periodic re-search churn); B2 (flicker near targets) |
| Mitigates | S3 (closer targets) |
| Leaves | SP's drawn line behind the player stays until SP itself recalculates. This was the reason for the refresh; it is cosmetic and SP's default behaviour for every caller. S3 cannot be fully removed while SP draws its own route. |

---

## 6. Summary matrix

| Failure mode | A harden | B global collision | C fixed routes + join | D SP query | E bridge fix |
|---|---|---|---|---|---|
| Path stops at the scene edge or stays truncated after a reload (S1, S4) | mitigates | **removes** | **removes** | **removes** | — |
| Path vanishes on A* failure or cap (S1) | **removes** (keep last good) | **removes** | **removes** (body) | **removes** | — |
| Recalculates or changes shape while walking (S2) | mitigates | **removes** (deviation-only) | **removes** | mitigates | **removes** (for SP) |
| SP line flickers near targets (S2) | — | — | — | **removes** | **removes** |
| Differs with SP provider (S3) | — | mitigates | — | **removes** | mitigates |
| Floor or minimap segments drop out (S1, S4) | **removes** (render fixes) | needs the same render fixes | needs the same render fixes | needs the same render fixes | — |
| Minimap line spills over orbs and side panel (S5) | needs the minimap clip (4.2a) | needs the minimap clip | needs the minimap clip | needs the minimap clip | — |
| Needs SP installed | no | no | no | **yes** | n/a |
| Maintenance burden | low | medium (data refresh) | medium (per-tier routes) | low | low |

**Rendering fixes apply under every option.**
- Floor: draw per-tile, or clip long segments to the scene, instead of dropping them.
- Minimap: clip to the minimap shape (SP's sprite-mask polygon, or at least an ellipse of the minimap widget; see 4.2a), then use an uncapped `localToMinimap`.

## 7. Recommendation (robustness first)

1. **Do E and the render fixes now.** Both are cheap and independent. Together with the minimap clip from 4.2a, they remove the SP flicker, the segment drop-outs and the minimap spill (S5).
2. **Adopt C for the route body, with data generated by B offline.**
   - The rotation's legs are fixed, so a precomputed per-tile route per (leg, agility tier) is the only option that removes truncation, recalculation and scene dependence *by construction* for the in-plugin provider.
   - Generating it from SP's BSD-2 collision data in a test or dev tool avoids hand-capture error and gives a regression check.
   - Keep live scene A* only for the short join from the player to the route, with Option A's "keep last good path" rule.
3. **Consider D later** if we want the SP provider to look identical to ours. Use SP as an oracle and keep our renderer, rather than letting SP draw.

## Uncertainties and things not verified

- **Runtime behaviour is inferred from code.** The exact moment the clamped path ends visually (R2) is inferred from reading the code, not observed in-game.
- **The SP `finishDistance` clear-then-re-post loop (B2) is inferred.** It follows from SP's code and our refresh code. It has not been reproduced.
- **The collision zip entries' format** is SP's own `SplitFlagMap` layout. Reusing it means porting or reimplementing that reader (about 200 lines). We have not checked whether the shortest-path-tooling licence matches SP's.
- **Other route-drawing plugins** (for example clue and agility helpers) were not surveyed. SP and QH are the two widely used hub plugins that draw multi-tile routes, and they cover both the "global pathfinding" and "authored polyline" models.
