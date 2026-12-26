# Zeah Rune-Crafting Rotation

Domain vocabulary for the plugin's guided rotation through the Arceuus blood/soul rune-crafting method: mining dense essence, veneration, chiselling, and crafting at the altar.

## Language

**Trip**:
One full cycle of the rotation, from the first block mined through crafting runes at the altar, ending back at the start of a fresh Load.
_Avoid_: Run, Cycle

**Load**:
One full inventory of essence blocks mined in a single mining pass. A Trip consists of exactly two Loads (First Load, Second Load) before crafting.
_Avoid_: Inventory, Batch

**Venerate**:
Converting a Load's Dense Blocks into Dark Blocks at the Dark Altar.
_Avoid_: Convert, Charge

**Chisel run**:
Chiselling a Load's Dark Blocks into Fragments while walking back toward the mine. Only the First Load has one: there is no Third Load, so the Second Load's leftover Dark Blocks are chiselled while walking to the altar instead - see ADR-0001.
_Avoid_: Chiselling session

**Fragment stack full**:
The Fragment count has reached the craft-readiness threshold, regardless of whether any Dark Blocks remain unchiselled. Distinct from Inventory full (all inventory slots occupied) — a different condition that happens to share the word "full".
_Avoid_: Full (bare), Maxed

**Resume**:
Re-establishing where in the Trip the player is after the plugin has lost its memory of it (logout, client restart, plugin toggle), so the next instruction matches the Trip's true position — e.g. after venerating the Second Load, Resume must point to the altar, not the mine.
_Avoid_: Continuation, Recovery

**Leg**:
One walk of the Trip between two of its fixed places: a runestone, the Dark Altar, or the Blood or Soul Altar. Each Leg has fixed waypoints and a set of Agility shortcuts it may use.
_Avoid_: Segment, Stage

**Route**:
The fixed, tile-by-tile line the plugin draws for one Leg at one Agility tier. It is the same on every Trip and is never searched for while playing.
_Avoid_: Path (for the fixed line)

**Agility tier**:
One of five bands of base Agility level, each adding one of the area's shortcuts: below 49 (none), 49–51 (boulder), 52–68 (east scramble), 69–72 (north scramble), 73 and up (west scramble). Always the base level, never the boosted one.
_Avoid_: Agility bracket, Shortcut level

**One-click**:
The state in which the Blood Altar is loaded while the player stands beside the Dark Altar, so it can be clicked from there without first walking the Leg to it. Lost when the loaded area shifts away from the Blood Altar; a relog at the Blood Altar restores it for later Trips, while one a few tiles south of the Dark Altar restores it for that Trip only. Either relog must keep the Trip; see **Resume**.
_Avoid_: Altar shortcut, Long-click

**Join**:
The short, live-computed line from the player's tile onto the nearest point ahead on the Route.
_Avoid_: Connector, Lead-in

**Step guidance**:
The status panel's `Next` row and the accompanying instruction for carrying out that step of the **Trip**.
_Avoid_: Helper text

**Idle**:
The player is waiting on their own next click: the current step has finished (Load full, runestone depleted, Venerate done, Chisel run done, runes crafted, or a walk ended) and the next one has not been started. Not the same as standing still: mining or chiselling in place is not Idle.
_Avoid_: AFK, Standing still
