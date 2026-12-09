# Research: why the Blood Altar is (sometimes) clickable from the Dark Altar

Ticket: [#20](https://github.com/JamsRepos/zeah-rc-helper/issues/20). Date: 2026-12-09.

## TL;DR

- **Mechanism.** The server tells the client to build a 104x104-tile scene (13x13 zones of 8x8 tiles)
  whose south-west corner is **6 zones south-west of the zone the player is standing in at that moment**.
  It rebuilds the scene only when the player gets **within 16 tiles of the scene edge**. Between rebuilds
  the scene base stays fixed. So whether the Blood Altar is in the scene depends on **where the player
  stood at the last map build**, not on where they stand now.
- **The magic condition.** The Blood Altar (object origin / footprint SW at `1716,3829`) is in the scene
  if and only if, at the last map build, the player stood at **y <= 3879** (zone row 484 or lower) and
  **1664 <= x <= 1767**. The Dark Altar sits at `y = 3882` (zone row 485). A build triggered while
  standing in the Dark Altar's own zone row gives `baseY = 3832`, which leaves out the altar's rows 3829-3831.
  That's three rows, so the altar misses by a hair.
- **Why the relog trick works.** Logging in (or world hopping) does a fresh build centred on the player.
  Logging in on the wiki's tile `1717,3878` (y <= 3879) gives `base = (1664, 3824)`, which contains
  both altars. Logging in at the Blood Altar itself gives `baseY = 3784`. Walking north from there, the
  next rebuild fires at `y = 3872` (local y 88), still in row 484, so again `baseY = 3824`.
- **How long it lasts.** Until the next rebuild. Any later rebuild re-centres on the tile you are on when it
  fires, so the setup is **path-dependent**. It survives as long as every rebuild that happens before you
  reach the Dark Altar fires while you are at `y <= 3879`. A world hop, a teleport, a death, a client restart
  or a relog all do a fresh build centred on wherever you are at that moment.
- **Detection.** Read the top-level scene base:
  `WorldPoint.isInScene(client.getTopLevelWorldView(), 1716, 3829)`. Re-evaluate it on
  `GameStateChanged` (`LOADING` → `LOGGED_IN`). It is cheap, deterministic, needs no reflection and
  doesn't wait for spawn events. The plugin can also **predict** the next rebuild: it fires when the
  player crosses `baseX+16 / baseX+88 / baseY+16 / baseY+88`. The plugin can then tell the player to cross
  that line at `y <= 3879`.
- **Reach 46 is not a client limit.** OSRS has no menu/click distance cap. 46 is just the Chebyshev distance
  from the southernmost tile next to the Dark Altar (`1718,3878`) to the altar footprint's north edge
  (`y = 3832`). The real limits are: (1) the altar is in the base scene, (2) it is rendered on screen
  (draw distance and camera), and (3) the server route-finder (a 128x128 search) can reach it.

## 1. How the scene is built

### 1.1 Size and units

RuneLite's API constants
([`Constants.java`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/Constants.java)):

- `SCENE_SIZE = 104`: "The width and length of the scene (13 chunks x 8 tiles)."
- `CHUNK_SIZE = 8`: "The width and length of a chunk (8x8 tiles)." The protocol calls a chunk a *zone*.
- `EXTENDED_SCENE_SIZE = 184`: the client-side extended scene (see 1.4).

### 1.2 Where the base goes

The server sends `REBUILD_LOGIN` (on login or hop) or `REBUILD_NORMAL` (while playing). The packet carries the
**player's current zone** (`zoneX = x >> 3`, `zoneZ = y >> 3`). See rsprot's
[`RebuildNormalV3`](https://github.com/blurite/rsprot/blob/master/protocol/osrs-240/osrs-240-model/src/main/kotlin/net/rsprot/protocol/game/outgoing/map/RebuildNormalV3.kt):
"@property zoneX the x coordinate of the local player's current zone".

The build area is that zone minus 6 zones on each axis. rsprot's
[`Infos.updateRootBuildAreaCenteredOnPlayer`](https://github.com/blurite/rsprot/blob/master/protocol/osrs-243/osrs-243-model/src/main/kotlin/net/rsprot/protocol/game/outgoing/info/Infos.kt)
says this "should always perfectly correspond to the actual build area that is sent via REBUILD_NORMAL_V2 or
REBUILD_REGION packets ... picks the coordinate as 6 zones to the south-west of them":

```kotlin
val centerZoneX = playerAbsoluteX ushr 3
val swZoneX = max(0, centerZoneX - 6)
```

So `baseX = ((x >> 3) - 6) * 8` and `baseY = ((y >> 3) - 6) * 8`. These values come from the tile the player
stood on **when the build happened**.

rsprot is a protocol library written to match the live OSRS client's packets, not Jagex code. Plugins can
read the same values from `WorldView.getBaseX()` and `WorldView.getBaseY()`, so they can be checked in game (§5).

### 1.3 When a rebuild happens

The server decides, so there is no first-party source. The evidence:

- RuneLite's own developers, in the
  [1.10.12 release post](https://www.runelite.net/blog/show/2023-09-09-1.10.12-Release), wrote:
  "Previously your character would have to move close to the edge, within 16 tiles, before the new map area
  was loaded in."
- RSMod (an OSRS server emulator) does exactly this in
  [`BuildAreaUtils.kt`](https://github.com/rsmod/rsmod/blob/main/api/utils/utils-map/src/main/kotlin/org/rsmod/api/utils/map/BuildAreaUtils.kt):

  ```kotlin
  public const val REBUILD_BOUNDARY: Int = ZoneGrid.LENGTH * 2   // 16 tiles
  public const val ZONE_VIEW_RADIUS: Int = SIZE / REBUILD_BOUNDARY // 6 zones
  // rebuild if dx < 16 || dz < 16 || dx >= 88 || dz >= 88  (dx/dz relative to base)
  ```

  [`PlayerBuildAreaProcessor`](https://github.com/rsmod/rsmod/blob/main/api/game-process/src/main/kotlin/org/rsmod/api/game/process/player/PlayerBuildAreaProcessor.kt)
  runs that check every tick. When it trips, the new build area is centred on the player's **current** zone.

Right after a build the player is at local 48-55 on each axis. A rebuild therefore fires after about 33-40 tiles
of travel in one direction. The rebuild resets **both** axes, even if only one of them crossed the line.

### 1.4 Extended scenes and WorldViews

- **Extended scene (RuneLite GPU).** "Extended map loading" in the GPU plugin
  ([`GpuPluginConfig`](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/gpu/GpuPluginConfig.java),
  default 3 zones, max 5) loads extra map **from the client cache** around the 104x104 scene, up to
  `EXTENDED_SCENE_SIZE = 184`.
  [`Scene.getExtendedTiles()`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/Scene.java)
  exposes it. It is a client-side rendering aid. The server's build area is unchanged: the release post says
  it "does not work in instances" and "can only load areas that it has seen before". So with
  `baseY = 3832` the Blood Altar can be **visible** in the extended band but still not in the base scene.

  *Inference (not verified from source):* this explains the reports that you can see the altar but can't
  click it. Objects in the extended band don't seem to be clickable. Without GPU or extended loading you
  would just see nothing there.
- **WorldView.** `client.getTopLevelWorldView()` is the normal map scene. Sub-world-views exist for world
  entities (Sailing boats) and don't matter in Arceuus. `WorldView.getBaseX/getBaseY/getSizeX/getSizeY`
  ([`WorldView.java`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/WorldView.java))
  describe the base scene, and
  [`WorldPoint.isInScene(WorldView, x, y)`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/coords/WorldPoint.java)
  is simply `baseX <= x < baseX + sizeX && baseY <= y < baseY + sizeY`.

## 2. The geometry at the Arceuus altars

Coordinates are from `ZeahRcArea.java`:

| Thing | Tile(s) | Zone (x>>3, y>>3) |
|---|---|---|
| Blood Altar footprint (4x4) | 1716-1719, 3829-3832 | (214, 478-479) |
| Dark Altar | 1718, 3882 | (214, 485) |
| Wiki "furthest tile south of the Dark Altar" / `DARK_APPROACH` | 1717-1718, 3878 | (214, 484) |
| Dense runestones | 1761, 3853 / 1761, 3873 | (220, 481/484) |
| Blood walk westmost point | ~1659, 3881 | (207, 485) |

For the altar's origin tile `1716,3829` to be in the base scene:

- `baseY <= 3829` → `(zy - 6) * 8 <= 3829` → `zy <= 484` → **player y <= 3879 at build time**.
- `baseY + 104 > 3829` → `y >= 3774` (always true around here).
- `baseX <= 1716` → `zx <= 220` → **x <= 1767**.
- `baseX + 104 > 1719` → `zx >= 208` → **x >= 1664**.

Every tile in the Dark Altar's zone row (3880-3887) gives `baseY = 3832`, which misses the altar by three rows.
Row 484 (3872-3879) gives `baseY = 3824`, which includes it. That 8-tile band just south of the Dark Altar is
the whole trick, and it is why the wiki points at the tile directly south of the Dark Altar.

The OSRS Wiki
([Pay-to-play Runecraft training, "One-click Blood Altar"](https://oldschool.runescape.wiki/w/Pay-to-play_Runecraft_training#One-click_Blood_Altar))
puts the player at `1717,3878` and notes:

> If the Blood Altar is not clickable from the indicated tile, logging out and back in from the indicated
> tile can be necessary. This should only be necessary once, after which the rest of the log-in session
> should keep working.

`1717,3878` is in zone row 484, so a login there gives `base = (1664, 3824)`. This matches the model.

## 3. Why logging in at the Blood Altar works

A login at the Blood Altar (around `1720,3833`, zone (215, 479)) gives `base = (1672, 3784)`. The Dark Altar
(local y 98) is outside the rebuild margin. As the player walks north, a rebuild fires at local y 88, which is
`y = 3872` (row 484). That gives `baseY = 3824`, which still contains the Blood Altar. If nothing else rebuilds
before they stand south of the Dark Altar, the altar stays clickable.

Logging in at the wiki tile is the more direct version: it puts the build in row 484 straight away.

## 4. Does it survive...?

| Event | Effect |
|---|---|
| Standing still / walking within the margin | Kept. There's no rebuild until you come within 16 tiles of the scene edge. |
| Walking the loop | **Path-dependent.** Each rebuild re-centres on the tile where it fires. It's fine if the last rebuild before the Dark Altar fires at y <= 3879 and x in 1664..1767. |
| World hop | Fresh `REBUILD_LOGIN` centred on the hop tile. It works if you hop from row <= 484, and breaks if you hop from the Dark Altar's row (y >= 3880). |
| Teleport | A far teleport always rebuilds at the destination. What you have on return depends on where the next rebuilds fire. |
| Client restart / relog / disconnect | Same as a login: centred on the logout tile. |

The wiki says "only necessary once". That is only true if the player's usual route keeps every rebuild in the
good band. A dead-reckoning simulation of the plugin's routes, using the 16/88 rule and the waypoints in
`ZeahRcArea.BLOOD_APPROACH` (mine → 69 shortcut → Dark Altar was estimated), gives this:

1. On the mine → Dark Altar leg, a rebuild set at the mine (`base = (1712, 3800)`) fires again when the player
   crosses `x = 1727` going west.
2. If the player is at y >= 3880 at that moment (on the Dark Altar's row), the result is `baseY = 3832` and
   **the altar is lost**.
3. If they cross `x = 1727` at y <= 3879, the result is `baseY = 3824` and it is kept.

So the setup lasts **until the first rebuild that fires inside the Dark Altar's zone row (y 3880-3887) or west
of x = 1664**. That can happen on the very next lap, depending on the exact tiles the player walks. This is
why players experience it as unreliable without the relog. The plugin's existing `DARK_APPROACH` hint
(reach `1718,3878` before touching the Dark Altar) helps only if the player is already on row 3878/3879
when the rebuild fires. The rebuild fires around `x = 1727`, which is before the player reaches the approach tile.

**Verify in game.** The rebuild rule is from emulator and RuneLite-developer sources, not from Jagex.
Log `wv.getBaseX(), wv.getBaseY()` and the player tile on every `GameStateChanged(LOADING)` across a few laps.
This confirms (a) the 16-tile trigger and (b) the exact tile where the rebuild fires on the real route.

## 5. Detecting it from a plugin

These are all allowed hub techniques: no reflection, no scene scan per frame.

1. **Primary signal: scene base.** This is deterministic and available immediately after `LOGGED_IN`:

   ```java
   WorldView wv = client.getTopLevelWorldView();
   boolean altarLoaded = wv != null && WorldPoint.isInScene(wv, 1716, 3829); // footprint SW / object origin
   ```

   Evaluate it on `GameStateChanged` (cache it at `LOGGED_IN`, which follows each `LOADING`) or read it per tick.
   It's two int reads. `SceneTracker.isBloodAltarInScene()` already does this as a fallback, using
   `ZeahRcArea.BLOOD_ALTAR (1717,3829)`. Both tiles share row 3829, so the answer is the same. Using the
   footprint SW is the more exact anchor.
2. **Confirmation: spawn events.** `GameObjectSpawned` / `GameObjectDespawned` for
   `ObjectID.ARCHEUS_ALTAR_BLOOD`, plus the one-shot `scanScene()` after `LOGGED_IN`, which the plugin already
   does. `SceneTracker.reset()` on `LOADING` already drops stale references. This signal agrees with (1) but
   arrives during the load, so (1) is the simpler single source of truth.
3. **Prediction.** Given `base` and the player's tile, the next rebuild fires when
   `x - baseX < 16 || x - baseX >= 88 || y - baseY < 16 || y - baseY >= 88`. The new base will be
   `((x>>3)-6)*8, ((y>>3)-6)*8` for the tile where it fires. With this the plugin can:
   - warn before the rebuild ("cross here at y <= 3879"), for example by highlighting the rebuild line
     `x = baseX + 15` on the row band 3872-3879 on the mine → Dark Altar leg;
   - or, when `altarLoaded` is false at the Dark Altar, suggest the fix, such as relogging on `1717,3878` or
     walking south into row 484 and then far enough to force a rebuild.

   Treat this prediction as a hint only. The server owns the rule, so (1) stays the authority.

Avoid: scanning `Scene.getExtendedTiles()` for the altar. It may find the render-only copy in the extended
band, which looks loaded but isn't clickable (see 1.4).

## 6. Is reach 46 a hard limit?

No. Nothing in the RuneLite API or the protocol caps the menu or click distance to an object. 46 is geometry:
the Chebyshev distance from `1718,3878`, the southernmost standable tile by the Dark Altar per the wiki, to the
altar footprint's north edge at `y = 3832`. The plugin's commit `3f3ed90` measured it in game. What actually
limits a long click is:

1. **The altar must be in the base scene** (above). A loc that isn't in the scene can't be clicked.
2. **It must be rendered on screen.** RuneLite GPU draw distance defaults to 50 tiles, max 184
   (`GpuPlugin.MAX_DISTANCE`, [`GpuPluginConfig`](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/gpu/GpuPluginConfig.java)).
   The camera also has to show it. The wiki recommends Resizable mode and the Camera plugin's extra zoom-out
   and pitch for this reason. Moving further north than 46 shrinks the margin under the default 50-tile draw
   distance, and the ridge and fence get in the way.
3. **The server must be able to path to it.** OSRS-style route-finding searches a 128x128 grid centred on the
   player. See RSMod's
   [`RouteFinding.kt`](https://github.com/rsmod/rsmod/blob/main/engine/routefinder/src/main/kotlin/org/rsmod/routefinder/RouteFinding.kt),
   `DEFAULT_SEARCH_MAP_SIZE = 128`, emulating the live server. That allows about ±64 tiles. The walk around
   the ridge (west to x about 1659, south to y about 3829) stays within that from the Dark Altar.

So `REACH = 46` is a sensible "stand here first" threshold for the default setup, not a client constant.
Users with a lower draw distance may need to be closer. Users with a higher draw distance and good camera
angles could click from further north, as long as the base-scene condition holds.

## Sources

- RuneLite API: [`Constants`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/Constants.java),
  [`WorldView`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/WorldView.java),
  [`Scene`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/Scene.java),
  [`WorldPoint`](https://github.com/runelite/runelite/blob/master/runelite-api/src/main/java/net/runelite/api/coords/WorldPoint.java)
- RuneLite GPU plugin: [`GpuPluginConfig`](https://github.com/runelite/runelite/blob/master/runelite-client/src/main/java/net/runelite/client/plugins/gpu/GpuPluginConfig.java)
- RuneLite blog, [1.10.12 release (extended map loading, "within 16 tiles")](https://www.runelite.net/blog/show/2023-09-09-1.10.12-Release)
- rsprot (OSRS protocol library): [`RebuildNormalV3`](https://github.com/blurite/rsprot/blob/master/protocol/osrs-240/osrs-240-model/src/main/kotlin/net/rsprot/protocol/game/outgoing/map/RebuildNormalV3.kt),
  [`Infos.updateRootBuildAreaCenteredOnPlayer`](https://github.com/blurite/rsprot/blob/master/protocol/osrs-243/osrs-243-model/src/main/kotlin/net/rsprot/protocol/game/outgoing/info/Infos.kt)
- RSMod (OSRS server emulator): [`BuildAreaUtils`](https://github.com/rsmod/rsmod/blob/main/api/utils/utils-map/src/main/kotlin/org/rsmod/api/utils/map/BuildAreaUtils.kt),
  [`PlayerBuildAreaProcessor`](https://github.com/rsmod/rsmod/blob/main/api/game-process/src/main/kotlin/org/rsmod/api/game/process/player/PlayerBuildAreaProcessor.kt),
  [`RouteFinding`](https://github.com/rsmod/rsmod/blob/main/engine/routefinder/src/main/kotlin/org/rsmod/routefinder/RouteFinding.kt)
- OSRS Wiki: [Pay-to-play Runecraft training, "One-click Blood Altar"](https://oldschool.runescape.wiki/w/Pay-to-play_Runecraft_training#One-click_Blood_Altar),
  [Blood Altar (Kourend)](https://oldschool.runescape.wiki/w/Blood_Altar_(Kourend))
- Plugin source: `src/main/java/com/zeahrchelper/{BloodAltarReach,SceneTracker,ZeahRcArea,ZeahRcHelperPlugin}.java`

### Confidence

- **High:** the 104 scene, 8x8 zones, base = player zone − 6 (rsprot, RuneLite constants), the
  `isInScene` semantics, and the altar geometry.
- **Medium-high:** the 16-tile rebuild margin. RuneLite devs and RSMod agree, but Jagex's server code isn't public.
- **Medium:** the exact rebuild point on the real route (the simulation used estimated waypoints), and the claim
  that the extended band isn't clickable. Confirm both with the logging in §4.
