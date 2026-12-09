# Idle and reminder notifications: detection and delivery

Research for GitHub issue #21. The question: how should the plugin detect "you've stopped and need to act", and how should it tell the player (and the "no active blood essence" / low-charges reminders) through RuneLite's `Notifier` without spamming them?

All RuneLite links are pinned to commit [`e3559b5`](https://github.com/runelite/runelite/tree/e3559b5471ed13fe1e884ada3b15fc49de5dad89), `master` as of 2026-12-09. Line numbers refer to that commit.

Short names used below:

- `INP` = [`plugins/idlenotifier/IdleNotifierPlugin.java`](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java)
- `INC` = [`plugins/idlenotifier/IdleNotifierConfig.java`](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierConfig.java)
- `Notifier` = [`Notifier.java`](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/Notifier.java)
- `Notification` = [`config/Notification.java`](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/config/Notification.java)
- `RLC` = [`config/RuneLiteConfig.java`](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/config/RuneLiteConfig.java)

## TL;DR

1. **Use `Notifier` with `Notification`-typed config items.** Every core and popular plugin delivers notifications this way. The user gets a checkbox plus a gear button for per-notification tray, sound, focus, flash and game-message overrides at no cost to us. By default nothing fires while the client is focused, so the in-client tint should stay for the focused case.
2. **Detect "action needed", not "standing still".** The current "same tile for N seconds and not animating" check fires during legitimate pauses (e.g. waiting at the runestone) and has no idea what comes next. Trigger on the end of an activity instead: mining stops when the inventory is full or the runestone's varbit goes depleted, venerating shows up as an inventory change (dense to dark), chiselling ends when dark blocks reach 0, crafting shows up as fragments dropping. Then add a short grace delay and say what the next `RotationStep` is ("Zeah RC: Venerate").
3. **Notify on the transition, not the state.** Fire once when the condition starts, re-arm only when it clears. Optionally allow a user-set re-notify interval that defaults to 0 (off). This is the pattern core Idle Notifier uses for HP, prayer and energy, and the one `afk-blood-rc-helper` uses for its action prompts.
4. **Blood essence**: "no active essence" fires once per entry into the blood mode or area with inactive or no essence, and re-arms on activation or on leaving. "Low charges" fires once when charges *cross* the threshold, and re-arms when charges rise again (a new essence is activated).

## 1. How core Idle Notifier detects idleness

### Signals and timers

Idle Notifier keeps three independent "last active" timestamps. One wait duration covers all three: `getIdleNotificationDelay`, default **5000 ms** ([INC L95-104](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierConfig.java#L95-L104)).

| Signal | Armed by | Fires when | Default |
|---|---|---|---|
| Animation idle (`animationidle`) | `onAnimationChanged` sees an animation on a **whitelist** of skilling animations and records `lastAnimation` + `lastAnimating` ([INP L126-486](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L126-L486)) | the player's animation has been `-1` for at least the delay ([`checkAnimationIdle`, INP L931-960](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L931-L960)) | ON |
| Interaction idle (`interactionidle`) | `onInteractingChanged` targets an NPC with an "Attack" option or a "Fishing spot" ([INP L489-518](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L489-L518)) | the interaction has been null for at least the delay and there have been no own hitsplats for 8 ticks ([`checkInteractionIdle`, INP L841-871](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L841-L871)) | ON |
| Movement idle (`movementidle`) | the world tile changes | same tile, animation `-1`, for at least the delay. Fires once per stop (`notifyPosition` latch), and is suppressed if the player was just coming out of a whitelisted animation ([`checkMovementIdle`, INP L962-991](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L962-L991)) | **OFF** |

Other details worth copying:

- **Unknown animations disarm the timer.** The switch's `default:` sets `lastAnimation = -1`, so animations outside the whitelist never produce a notification. `case -1` only refreshes `lastAnimating` ([INP L478-485](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L478-L485)). This is why it doesn't fire after walking, banking, etc.
- **Recent input resets everything.** In `onGameTick`, if the mouse was pressed in the last 1000 ms or `getKeyboardIdleTicks() < 10` (client ticks, 20 ms each), it calls `resetTimers()` and returns ([INP L593-606](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L593-L606)). A player who is actively clicking is never told they're idle.
- **Notifications cancel each other.** When animation idle fires it clears the interaction timer, and the reverse also holds (L951-954, L861-864). Movement idle returns true only if `lastAnimation == -1`. So one stop produces one notification.
- **Threshold notifications latch.** `checkLowHitpoints` fires once when HP drops to or below the threshold and re-arms (`notifyHitpoints = false`) only once HP goes back above it ([INP L745-767](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L745-L767)). Prayer, energy, oxygen, spec, the idle-logout warning and the 6h warning all follow the same shape.
- **Login and hop reset** the timers (`onGameStateChanged`, L533-559).

### Animation IDs relevant to us

Constants are from [`net.runelite.api.gameval.AnimationID`](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-api/src/main/java/net/runelite/api/gameval/AnimationID.java).

| Activity | Animation | In Idle Notifier whitelist? |
|---|---|---|
| Mining dense runestone | `HUMAN_MINING_*_PICKAXE` (+ `_WALL`, `_NOREACHFORWARD`, `PICKAXE_POWER_SWING_*`) | Yes, [INP L332-372, L374-411](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L332-L411) |
| Chiselling dark blocks | `ARCEUUS_CHISEL_ESSENCEBLOCK` (7202), `ARCEUUS_CHISEL_ESSENCE` (7201) | Yes, [INP L353-354](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/idlenotifier/IdleNotifierPlugin.java#L353-L354). `ARCEUUS_CHISEL_ESSENCE_PRIORITY` (9399) exists in gamevals but is **not** whitelisted. Which ID dark-block chiselling actually plays needs checking in-game. |
| Venerating at the Dark Altar | one-shot action, no sustained skilling animation | No |
| Binding at the Blood/Soul altar | `HUMAN_RUNECRAFT` (791), one-shot | No (no runecrafting IDs in the switch) |
| Walking / running | pose animation (`getPoseAnimation() != getIdlePoseAnimation()`), not `getAnimation()` | Only via movement idle (off by default) |

**What this means for us:** core Idle Notifier already covers "stopped mining" and "stopped chiselling" five seconds after the animation ends. It covers nothing for venerate, bind or walking, which are exactly the Zeah RC steps where the player has to click the next thing. That gap is why people bolt on other notifiers. It also means some users run Idle Notifier alongside us, so our notification should add the *next step*, not duplicate "you are idle".

## 2. The Notifier / Notification API

### `Notification` config type (since RuneLite commit [`bf335dc`](https://github.com/runelite/runelite/commit/bf335dc399be7a3592ea4a75680341dcbc97d12f), "config: add notification overrides", 2024-03-31)

- A `@ConfigItem` whose return type is `Notification` is shown as a **checkbox plus a gear button**. The gear opens `NotificationPanel` with per-notification overrides ([`ConfigPanel.createNotification`, L677-711](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/plugins/config/ConfigPanel.java#L677-L711)).
- Fields: `enabled`, `initialized`, `override`, `tray`, `requestFocus` (`OFF/TASKBAR/REQUEST/FORCE`), `sound` (`OFF/NATIVE/CUSTOM` + `soundName`, `volume`), `timeout`, `gameMessage`, `flash` + `flashColor`, `sendWhenFocused` ([Notification L42-64](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/config/Notification.java#L42-L64)).
- Use `Notification.ON` / `Notification.OFF` as defaults. The serializer accepts the legacy strings `"true"`/`"false"` and turns them into an enabled or disabled `Notification` ([Notification L84-92](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/config/Notification.java#L84-L92)). An existing **boolean** key can therefore be retyped to `Notification` under the *same key name* without losing the user's on/off choice, so no migration is needed. (Don't do this for `idleFlash`: it means "tint", which is a different thing.)

### What `Notifier.notify(Notification, String)` does ([Notifier L157-229](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/Notifier.java#L157-L229))

1. Returns at once if the notification is disabled.
2. If the user hasn't overridden it, it uses the global RuneLite notification settings (`defaultNotification`, L133-143).
3. It **always** posts `NotificationFired` on the event bus (L173). Watchdog, for one, listens for this event ([`NotificationFiredAlert`](https://github.com/adamk33n3r/runelite-watchdog/blob/master/src/main/java/com/adamk33n3r/runelite/watchdog/alerts/NotificationFiredAlert.java)), so our notifications become triggers in those plugins.
4. **If the client is focused and `sendWhenFocused` is false, it stops there (L175-178).** That means no tray, no sound, no flash and no game message.
5. Otherwise it does focus request or taskbar flash, a tray/OS notification (titled "RuneLite - <player>"), native beep or a custom sound from `.runelite/notifications/`, a CONSOLE game message, and a screen flash drawn by core (`processFlash`, L248-300: 2 s, or until the user interacts).

Global defaults in [RLC L227-339](https://github.com/runelite/runelite/blob/e3559b5471ed13fe1e884ada3b15fc49de5dad89/runelite-client/src/main/java/net/runelite/client/config/RuneLiteConfig.java#L227-L339): tray **on**, request focus **off**, sound **native**, game message **off**, flash **disabled**, notify when focused **off**, flash colour `rgba(255,0,0,70)`.

**What this means for us:** with defaults, a `Notifier` notification reaches only a player who has alt-tabbed away, which is exactly the AFK case. Our `IdleTintOverlay` is the only cue a *focused* player gets, so keep it as a separate opt-in (it already defaults off). Users who want the core flash while focused can set it per notification. We don't need to build our own sound, tray or focus code, and per the hub rules we shouldn't.

## 3. Mapping signals to our activities

The plugin already models the rotation (`RotationStep`: `MINE_FIRST`, `GO_DARK_FIRST` "Venerate", `CHISEL_AND_RETURN`, `GO_ALTAR`, `CRAFT_FRAGMENTS`, `CHISEL_AT_ALTAR`, `RETURN_TO_MINE`, ...) and tracks runestone state through `VarbitID.ARCEUUS_RUNESTONE_1/2` (`SceneTracker.mineableFromVarbits`). Recommended "action needed" triggers:

| Activity | End-of-activity signal (fire promptly) | Fallback | Notes |
|---|---|---|---|
| Mining dense essence | Inventory full (free slots = 0) **or** the runestone being mined goes depleted (`ARCEUUS_RUNESTONE_*` varbit) | mining animation ended + grace delay | Mining animations have short gaps between swings, which is why Idle Notifier waits 5 s. The inventory and varbit edges are exact and need no delay. This is what [Abex's Idle Notifier](https://github.com/abextm/abexs-idle-notifier/blob/cc5b664ead65a271be3e75df931c009b759d5747/src/main/java/abex/idlenotifier/AbexsIdleNotifierPlugin.java) does: it remembers the clicked "Mine" object and notifies when that object is gone or the inventory is full. |
| Venerating | Inventory transition: dense count drops **and** dark count rises in the same diff | none needed | No sustained animation. Same as `TripState.venerated` in [afk-blood-rc-helper](https://github.com/staticvoid07/afk-blood-rc-helper/blob/c98c93973658f0751dce90f92ea13180cab8745f/src/main/java/com/afkbloodrchelper/TripState.java#L75-L81). |
| Chiselling dark blocks | Dark block count reaches 0 (and dense is 0) | chisel animation (7202) ended + grace delay | Matches ADR 0001 (keep chiselling until the last dark block). `finishedChiseling` in afk-blood-rc-helper ([L87-93](https://github.com/staticvoid07/afk-blood-rc-helper/blob/c98c93973658f0751dce90f92ea13180cab8745f/src/main/java/com/afkbloodrchelper/TripState.java#L87-L93)). |
| Crafting at Blood/Soul altar | Fragment count drops (bind happened) | none | `HUMAN_RUNECRAFT` is one-shot. Fragments are the reliable signal (`bound`, L100-105). The next step (chisel the rest, or return) is already known from `RotationStep`. |
| Walking | Not a trigger on its own. Walking is "busy" while the pose animation is not the idle pose or the tile changed this tick. | movement idle after the grace delay | Arriving *somewhere* isn't actionable. Only notify if the step still needs input after the player stops moving. Idle Notifier ships movement idle **off** by default for this reason. |

General rules:

- **Busy** = `getAnimation() != -1` **or** pose differs from the idle pose **or** the inventory changed within ~2 ticks. afk-blood-rc-helper uses a 1200 ms inventory-activity window and a 600 ms idle delay ([plugin L70, L566-588](https://github.com/staticvoid07/afk-blood-rc-helper/blob/c98c93973658f0751dce90f92ea13180cab8745f/src/main/java/com/afkbloodrchelper/AfkBloodRcHelperPlugin.java#L566-L588)). Our current `isBusy` already has the first two parts.
- **Action needed** = idle **and** the current `RotationStep` expects a click (not `IDLE`, not mid-chisel run) **and** no level-up dialog is open (afk-blood-rc-helper checks `InterfaceID.LevelupDisplay.UNIVERSE`).
- **Suppress while the user is giving input**: copy Idle Notifier's "mouse pressed < 1 s ago or keyboard idle < 10 client ticks → reset" guard.
- **Prompt immediately on exact edges** (venerate, bind, last block chiselled, inventory full, runestone depleted). Use the grace delay (`idleReminderSeconds`, or a ms-level delay) only for the animation and movement fallbacks.
- Message format: `"Zeah RC: " + step label`. This tells the player *what* to do, which a generic "You are now idle!" can't.

## 4. Repeat policy (not spammy)

- **Edge-triggered with a latch.** Keep `notifiedForAction`. Set it when we notify, and clear it as soon as the player is busy again or the step changes. This is afk-blood-rc-helper's `notifyIfActionNeeded` ([L772-792](https://github.com/staticvoid07/afk-blood-rc-helper/blob/c98c93973658f0751dce90f92ea13180cab8745f/src/main/java/com/afkbloodrchelper/AfkBloodRcHelperPlugin.java#L772-L792)) and the `notifyHitpoints` latch in core.
- **Optional re-notify interval**, `@Units(SECONDS)`, `@Range(min = 0)`, default **0 = never**. If a value is set, re-fire only while the same condition holds and `now - lastNotify >= interval` (afk-blood-rc-helper `renotifyInterval`).
- **Blood essence, no active charge** (blood mode, in area, inventory has inactive essence or none): fire once when the condition starts (entering the area, switching to blood mode, or the essence running out). Re-arm only when it clears (an essence is activated, or the player leaves the area or mode). Prefer sending it at a natural pause, i.e. together with or just before the "Altar"/"Craft" prompt, since that is when the essence matters. Never fire it per tick or per overlay render.
- **Low charges** (`bloodEssenceLowCharges`): fire on the **crossing** from `> threshold` to `<= threshold`. Charges drop in chunks via the "extract power ... craft N extra runes" message in `ReminderService.onChatMessage`, so compare before and after at that point. Re-arm when charges go back above the threshold ("You activate the blood essence." sets them to 1000). Don't fire when charges are first *learned* from the Item Charges profile key while already below the threshold, or a login would trigger it. At most, show the overlay colour.
- Keep **separate `Notification` items** per reminder (idle/action, blood essence missing, low charges). Users can then silence one or route it differently via the gear panel. This is how Idle Notifier splits its eleven notifications (INC).

## 5. Config implications (current state → suggestion)

Current items in `ZeahRcHelperConfig` (reminder section):

| Key | Type / default | Today | Suggestion |
|---|---|---|---|
| `bloodEssenceReminder` | boolean / true | only shows the "Essence" overlay line (`StatusOverlay` L102) | keep as is (overlay) and add `bloodEssenceNotification` (`Notification`, default OFF) |
| `bloodEssenceLowCharges` | int / 100 | only colours the overlay line (`StatusOverlay` L201) | keep. It becomes the threshold for a crossing notification under the same `Notification` item or a separate `lowChargesNotification` |
| `idleReminderSeconds` | int 3-120 / 15 | same-tile timer | keep the key (renaming needs a migration). Reuse it as the grace delay for the animation and movement fallbacks only. |
| `idleFlash` | boolean / false | in-client tint | keep. It's the focused-client cue `Notifier` won't give by default. |
| *(new)* `actionNotification` | `Notification` / OFF | none | "Notify when the next step needs you", message `Zeah RC: <step>` |
| *(new)* `renotifySeconds` | int ≥0 / 0 | none | shared re-notify interval |

On defaults: core's animation and interaction idle default to `Notification.ON` (INC L45-58). afk-blood-rc-helper defaults to OFF. Shipping OFF avoids double alerts for users who also run core Idle Notifier, and matches this plugin's opt-in style (`idleFlash` false). Shipping ON is more discoverable. Either choice is legal; it's a product decision.

## 6. Hub rule constraints (AGENTS.md)

- `Notifier` usage is standard (core Idle Notifier, many hub plugins). Notifications for skilling and routing are not covered by the boss or PvP restrictions. Zeah RC is not a boss or wave minigame.
- No input injection. The notification may request focus (a user setting), but must never click or type.
- No third-party server, so no `warning` field is needed. We don't need to ship sound files: custom sounds come from the user's `.runelite/notifications/` via `NotificationSound.CUSTOM`.
- `notify()` runs on the client thread and does its own async sound and OS calls (`executorService.submit`), so there's nothing extra to do.
- Diagnostics belong in `log.debug` (Notifier itself logs at debug, L172). No `log.info` per event.
- Use gameval constants (`AnimationID.ARCEUUS_CHISEL_ESSENCEBLOCK`, `VarbitID.ARCEUUS_RUNESTONE_1`, `InterfaceID.LevelupDisplay.UNIVERSE`) and no magic numbers.
- New keys only. Never rename `idleReminderSeconds` or `idleFlash` without a migration.

## 7. Other plugins and patterns worth copying

- **[afk-blood-rc-helper](https://github.com/staticvoid07/afk-blood-rc-helper/tree/c98c93973658f0751dce90f92ea13180cab8745f)** (same activity): a `Notification` item `notifyAction` (default OFF), `renotifyInterval` (s, default 0), `idleDelay` (ms, default 600), immediate prompts on inventory transitions (`promptNow`), an inventory-activity busy window, level-up suppression, and a tint paused by hotkey. This is the closest template.
- **[Abex's Idle Notifier](https://github.com/abextm/abexs-idle-notifier/tree/cc5b664ead65a271be3e75df931c009b759d5747)**: notifies on target depletion. It records the object from the "Mine" menu click and fires when the object is gone from its tile or the inventory is full. This is a better "stopped mining" signal than waiting for the animation to time out.
- **[Watchdog](https://github.com/adamk33n3r/runelite-watchdog)** and **[Advanced Notifications](https://github.com/Zakru/advanced-notifications/tree/2e612283c78ead42d253a34ca44228a6bfa27154)**: user-configurable alert routers. Watchdog can trigger on `NotificationFired`, and Advanced Notifications fires the generic RuneLite notification on edge conditions ("count *becomes* ≤ N"). Going through `Notifier` makes our alerts composable with them. It also confirms the edge-trigger design ("becomes", not "is").

## Open questions (need in-game confirmation)

- Which chisel animation ID plays for dark essence blocks: 7202 `ARCEUUS_CHISEL_ESSENCEBLOCK` or 9399 `ARCEUUS_CHISEL_ESSENCE_PRIORITY`?
- Does the depleted-runestone varbit flip before or after the player's mining animation stops? This decides whether the varbit edge alone is enough.
- Does venerate play an animation long enough to matter, or is the inventory diff always on the same tick?
