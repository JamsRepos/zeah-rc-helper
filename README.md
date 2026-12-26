# Jam's Arceuus Runecrafting

A click-here helper for Arceuus blood and soul runecrafting. It highlights what to click next, draws a path there, and keeps your inventory counts and gear reminders in one small panel.

This plugin conflicts with [Easy Arceuus Runecrafting](https://github.com/poi56iop/easy-arceuus-runecrafting). Only one can be enabled at a time.

## What you see

- **Next click** — the runestone, shortcut, or altar you should click is highlighted.
- **Path** — a line on the floor and/or minimap to where you are going. Shortcuts you qualify for are used automatically. Choose where it draws (or turn it off) under Path display.
- **Blood altar from Dark Altar** — after the second venerate, a filled tile marked **Stand Here** appears south of the Dark Altar; stand on it, then **Click Here** on the Blood Altar. The status panel spells out the same step. Paths to the Dark Altar use that stand tile so the Blood Altar stays loaded.
- **Relog here** — if the Blood Altar wasn't loaded at the Dark Altar, a tile beside the Blood Altar is marked once you finish crafting. Log out and back in there to click it from the Dark Altar on later trips.
- **Fragment count** — the fragment stack in your inventory shows how many you have.
- **Status panel** — what to do next, plus:
  - **Essence** — a reminder in Blood mode when essence is missing, needs activating, or is low on charges
  - **Stats** — Trips and Bloods or Souls for the current rune type. Counters are available in the runecrafting area even with rotation guidance off. When only counters are visible, the panel shrinks to fit them. **Stat values** chooses Session, Total, or Session/Total.

Right-click the status panel for **Reset session & totals** if you need a clean slate.
- **Reminders** — the same panel tells you if you are missing a chisel, pickaxe, lantern, or blood essence, or if you have stood still too long.

Bloods show in red and Souls in teal. Auto uses souls at 90 Runecraft, otherwise bloods.

## The rotation

Same loop for bloods (77 Runecraft) and souls (90). Only the final altar changes.

1. Mine a full inventory of dense essence.
2. Venerate at the Dark Altar.
3. Chisel into fragments while running back to the mine.
4. Mine a second inventory (keep the fragment stack).
5. Venerate the second inventory.
6. Run to the Blood or Soul Altar.
7. Craft the fragments.
8. Chisel the remaining dark blocks.
9. Craft the second batch, then return to the mine.

## What to bring

- A **chisel** (jeweller's chisel is fine) and a **pickaxe**
- An **abyssal lantern** in the shield slot
  - Bloods: blisterwood (best), magic, or redwood
  - Souls: magic or redwood (willow also works). Blisterwood only helps bloods.
- **Blood essence**, activated, if you are doing bloods

## Settings

Everything is on by default except the idle screen tint.

| Setting | What it does |
| --- | --- |
| Rune type | Blood, Soul, or Auto (souls at 90 Runecraft) |
| Enable rotation guidance | Turns step guidance, click highlights, Routes, and the inventory fragment count on or off |
| Highlight next click | Outline on the next object |
| Path display | Where the path is drawn: floor & minimap, floor only, minimap only, or off |
| Show status panel | Shows or hides the entire panel |
| Show step guidance | Shows the Next row and its instruction when rotation guidance is on |
| Show stats | Trip and rune counters section on the panel |
| Trips / Rune counts | Which rows appear in the stats section |
| Stat values | Session, Total, or Session/Total |
| Gear reminders | Warn if chisel, pickaxe, or lantern is missing |
| Check lantern logs | Warn if the lantern is unlit or using logs that do not help this method |
| Blood essence reminder | Warn to bring / activate essence, and when charges are low (bloods only) |
| Low essence charges | Charge count that triggers the low-charge reminder (default 100). Set to 0 to disable low-charge reminders and notifications |
| Idle reminder | How long you can stand still before a warning |
| Idle screen tint | Optional faint tint when idle |

---

## Development

Requires JDK 11+.

```bash
./gradlew test        # unit tests
./gradlew shadowJar   # build plugin jar
./gradlew run         # launch dev client
```

For Jagex accounts, follow [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).

## License

BSD-2-Clause. See [LICENSE](LICENSE).
