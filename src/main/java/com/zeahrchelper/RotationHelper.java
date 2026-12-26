package com.zeahrchelper;

import java.awt.Color;
import java.util.List;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.Skill;
import net.runelite.api.TileObject;
import net.runelite.api.WorldView;
import net.runelite.api.coords.WorldPoint;

@Slf4j
@Singleton
public class RotationHelper
{
	private static final int SOUL_LEVEL = 90;
	private static final int AT_ALTAR_TILES = 12;
	private static final int NEAR_ALTAR_TILES = 24;
	private static final String RELOG_HINT_DETAIL =
		"One-click was lost: log out and back in here to keep it on later Trips";

	private final Client client;
	private final ZeahRcHelperConfig config;
	private final InventoryChecker inventoryChecker;
	private final ReminderService reminderService;
	private final SceneTracker sceneTracker;
	private final RcPathRouter pathRouter;

	@Getter
	private HelperAction currentAction = HelperAction.idle();

	@Getter
	private InventorySnapshot snapshot = new InventorySnapshot(
		0, 0, 0, 28, false, false, false, false, false, false, -1, true, false, 0, 0, false, false);

	@Getter
	private RcMode resolvedMode = RcMode.BLOOD;

	@Getter
	private final SessionStats sessionStats;

	private final TripProgress trip;
	/** True after the player clicks the Blood Altar during GO_ALTAR — hide Stand Here while walking. */
	private boolean bloodAltarClickCommitted;
	/** The loaded scene's base and the player's tile last tick, for logging where a reload fired. */
	private int sceneBaseX = -1;
	private int sceneBaseY = -1;
	private WorldPoint lastTile;

	@Inject
	RotationHelper(
		Client client,
		ZeahRcHelperConfig config,
		InventoryChecker inventoryChecker,
		ReminderService reminderService,
		SceneTracker sceneTracker,
		RcPathRouter pathRouter,
		SessionStats sessionStats,
		TripProgress trip)
	{
		this.client = client;
		this.config = config;
		this.inventoryChecker = inventoryChecker;
		this.reminderService = reminderService;
		this.sceneTracker = sceneTracker;
		this.pathRouter = pathRouter;
		this.sessionStats = sessionStats;
		this.trip = trip;
	}

	/** Plugin start or stop: forget the Trip in memory; the account's saved Second Load stays. */
	public void reset()
	{
		trip.forget();
		onLoggedOut();
	}

	/** Back at the login screen: drop what the next login re-reads, but keep the Trip ({@link TripProgress}). */
	public void onLoggedOut()
	{
		trip.loggingOut();
		currentAction = HelperAction.idle();
		bloodAltarClickCommitted = false;
		sessionStats.clearBaselines();
		pathRouter.reset();
		inventoryChecker.reset();
	}

	/** A world hop loads the area around the player afresh, like a relog. */
	public void onWorldHop()
	{
		trip.loggingOut();
	}

	/** Restores the account's saved Second Load unless this account's Trip is already held in memory. */
	public void onLoggedIn(long accountHash)
	{
		trip.loggedIn(accountHash);
	}

	/** The active RS profile changed: re-read its saved Second Load (see {@link TripProgress#profileChanged}). */
	public void onProfileChanged()
	{
		trip.profileChanged();
	}

	public int getTripsCompleted()
	{
		return sessionStats.getTripsCompleted();
	}

	public int getBloodRunesCrafted()
	{
		return sessionStats.getBloodRunesCrafted();
	}

	public int getSoulRunesCrafted()
	{
		return sessionStats.getSoulRunesCrafted();
	}

	public int getTotalTrips()
	{
		return sessionStats.getTotalTrips();
	}

	public int getTotalBloodRunes()
	{
		return sessionStats.getTotalBloodRunes();
	}

	public int getTotalSoulRunes()
	{
		return sessionStats.getTotalSoulRunes();
	}

	/** Re-read lifetime totals after login when the RS profile is available. */
	public void reloadSessionTotals()
	{
		sessionStats.reloadTotalsFromProfile();
	}

	/** Zero session and lifetime trip/rune counters. */
	public void resetAllCounters()
	{
		sessionStats.resetAllCounters();
	}

	/**
	 * Inventory changed mid-tick (craft completes). Counts runes using fragment consumption
	 * so we do not wait for the next game tick.
	 */
	public void onInventoryChanged()
	{
		snapshot = inventoryChecker.scan();
		sessionStats.noteRuneInventory(
			snapshot.getBloodRunes(), snapshot.getSoulRunes(), snapshot.isHasFragments());
	}

	/** Player clicked the Blood Altar — drop the stand-tile hint for the rest of this GO_ALTAR step. */
	public void onBloodAltarClicked()
	{
		if (trip.getLastStep() == RotationStep.GO_ALTAR && resolvedMode == RcMode.BLOOD)
		{
			bloodAltarClickCommitted = true;
		}
	}

	public void update()
	{
		Player player = client.getLocalPlayer();
		WorldPoint start = player == null ? null : player.getWorldLocation();
		trip.noteTile(start);
		logSceneReload(start);
		if (!ZeahRcArea.isInArceuusRc(client))
		{
			currentAction = HelperAction.idle();
			bloodAltarClickCommitted = false;
			pathRouter.reset();
			snapshot = inventoryChecker.scan();
			sessionStats.noteRuneInventory(
				snapshot.getBloodRunes(), snapshot.getSoulRunes(), snapshot.isHasFragments());
			sessionStats.onGameTick();
			reminderService.update(snapshot, resolvedMode, false);
			return;
		}

		resolvedMode = resolveMode();
		snapshot = inventoryChecker.scan();
		reminderService.update(snapshot, resolvedMode, true);
		trip.crossCheck(snapshot);

		boolean atAltar = sceneTracker.isNearAltar(resolvedMode, AT_ALTAR_TILES);
		boolean nearAltar = atAltar || sceneTracker.isNearAltar(resolvedMode, NEAR_ALTAR_TILES);
		boolean atMine = start != null && sceneTracker.isAtMine(start);

		RotationStep step = RotationLogic.infer(snapshot, atAltar, nearAltar, atMine, trip.getLastStep(), trip.isSecondLoadReached());
		if (RotationLogic.isTripCompleteTransition(trip.getLastStep(), step))
		{
			sessionStats.noteTripComplete();
		}
		sessionStats.noteRuneInventory(
			snapshot.getBloodRunes(), snapshot.getSoulRunes(), snapshot.isHasFragments());
		sessionStats.onGameTick();
		if (step != RotationStep.GO_ALTAR)
		{
			bloodAltarClickCommitted = false;
		}
		if (step != trip.getLastStep())
		{
			log.debug("step {} → {} secondLoadReached={} tile={}",
				trip.getLastStep(), step, trip.isSecondLoadReached(), start);
		}
		trip.noteStep(step);
		boolean bloodAltarInScene = sceneTracker.isBloodAltarInScene();
		if (BloodAltarReach.isOneClickLost(step, resolvedMode, start, bloodAltarInScene))
		{
			trip.noteOneClickLost();
		}

		// Trip detection stays active even when the player turns off rotation guidance.
		if (!config.enableHelper())
		{
			currentAction = HelperAction.idle();
			pathRouter.reset();
			return;
		}

		BloodAltarReach.State altarReach = BloodAltarReach.evaluate(
			step,
			resolvedMode,
			start,
			bloodAltarInScene,
			bloodAltarClickCommitted);
		if (step == RotationStep.GO_ALTAR && resolvedMode == RcMode.BLOOD
			&& altarReach != BloodAltarReach.State.READY)
		{
			WorldView diagnosticView = client.getTopLevelWorldView();
			log.debug(
				"GO_ALTAR not ready: reach={} altarInScene={} bloodAltarSpawned={} reachTo={} tile={}"
					+ " sceneBase=({},{}) sceneSize=({},{})",
				altarReach, bloodAltarInScene, sceneTracker.getBloodAltar() != null,
				start == null ? -1 : BloodAltarReach.reachTo(start), start,
				diagnosticView == null ? -1 : diagnosticView.getBaseX(),
				diagnosticView == null ? -1 : diagnosticView.getBaseY(),
				diagnosticView == null ? -1 : diagnosticView.getSizeX(),
				diagnosticView == null ? -1 : diagnosticView.getSizeY());
		}

		TileObject destination = destinationObject(step, altarReach);
		boolean ownPath = !config.pathDisplay().isOff();
		// The loose atMine also covers the Dark Altar side of the ridge, where a mining step (e.g.
		// after finishing the chisel early) still needs the Route over the scramble.
		boolean inMinePocket = ZeahRcArea.isInMinePocket(start);
		WorldView worldView = client.getTopLevelWorldView();
		Predicate<WorldPoint> inScene = tile -> worldView != null
			&& WorldPoint.isInScene(worldView, tile.getX(), tile.getY());
		RcPathRouter.JoinSearch joinSearch = (from, to, hops) -> Pathfinder.find(worldView, from, to, hops);
		List<WorldPoint> path;
		if (altarReach == BloodAltarReach.State.STAND_THEN_CLICK)
		{
			path = pathRouter.joinTo(start, ZeahRcArea.DARK_APPROACH, ownPath, inScene, joinSearch);
		}
		else if (inMinePocket && (step == RotationStep.MINE_FIRST || step == RotationStep.MINE_SECOND))
		{
			// The runestone object is null while mining, so the line shows only when there's a stone to walk to.
			path = pathRouter.insideMine(
				start,
				destination == null ? null : destination.getWorldLocation(),
				ownPath,
				(from, to) -> joinSearch.find(from, to, List.of()));
		}
		else
		{
			path = pathRouter.pathTo(
				start,
				step,
				resolvedMode,
				runestoneTile(sceneTracker.chooseRunestone()),
				client.getRealSkillLevel(Skill.AGILITY),
				inMinePocket,
				ownPath,
				inScene,
				joinSearch);
		}
		RcPathRouter.ClickTarget click = nextClick(step, destination, path, start, inMinePocket, altarReach);
		boolean relogHint = BloodAltarReach.showsRelogHint(step, resolvedMode, start, trip.isOneClickLost());
		currentAction = new HelperAction(
			step,
			relogHint ? RELOG_HINT_DETAIL : detailFor(step, altarReach),
			path,
			click.getObject(),
			click.getTile(),
			colorFor(step),
			worldHintFor(altarReach),
			relogHint ? ZeahRcArea.BLOOD_ALTAR_STAND : null);
	}

	/** One-click depends on where the scene last reloaded (ADR-0003), so log each reload's tile. */
	private void logSceneReload(WorldPoint tile)
	{
		WorldView worldView = client.getTopLevelWorldView();
		if (worldView == null)
		{
			return;
		}
		if (worldView.getBaseX() != sceneBaseX || worldView.getBaseY() != sceneBaseY)
		{
			log.debug("scene reload: base ({},{}) → ({},{}) altarInScene={} tile={} previousTile={}",
				sceneBaseX, sceneBaseY, worldView.getBaseX(), worldView.getBaseY(),
				sceneTracker.isBloodAltarInScene(), tile, lastTile);
			sceneBaseX = worldView.getBaseX();
			sceneBaseY = worldView.getBaseY();
		}
		lastTile = tile;
	}

	/** Which of the two runestones the object is, or null for none. */
	private static WorldPoint runestoneTile(TileObject runestone)
	{
		if (runestone == null)
		{
			return null;
		}
		WorldPoint at = runestone.getWorldLocation();
		return at.distanceTo(ZeahRcArea.RUNESTONE_NORTH) < at.distanceTo(ZeahRcArea.RUNESTONE_SOUTH)
			? ZeahRcArea.RUNESTONE_NORTH
			: ZeahRcArea.RUNESTONE_SOUTH;
	}

	private RcPathRouter.ClickTarget nextClick(
		RotationStep step,
		TileObject destination,
		List<WorldPoint> path,
		WorldPoint start,
		boolean inMinePocket,
		BloodAltarReach.State altarReach)
	{
		if (altarReach == BloodAltarReach.State.STAND_THEN_CLICK)
		{
			return RcPathRouter.ClickTarget.of(null, ZeahRcArea.DARK_APPROACH);
		}
		return pathRouter.nextClick(step, destination, path, start, inMinePocket);
	}

	private TileObject destinationObject(RotationStep step, BloodAltarReach.State altarReach)
	{
		if (altarReach == BloodAltarReach.State.STAND_THEN_CLICK)
		{
			return null;
		}
		switch (step)
		{
			case MINE_FIRST:
			case MINE_SECOND:
				return sceneTracker.chooseRunestone();
			case GO_DARK_FIRST:
			case GO_DARK_SECOND:
				return sceneTracker.getDarkAltar();
			case GO_ALTAR:
			case CRAFT_FRAGMENTS:
			case CRAFT_REMAINING:
				return sceneTracker.altarFor(resolvedMode);
			case CHISEL_AT_ALTAR:
				return null;
			case CHISEL_AND_RETURN:
			case RETURN_TO_MINE:
				if (step == RotationStep.CHISEL_AND_RETURN)
				{
					Player p = client.getLocalPlayer();
					TileObject stone = sceneTracker.chooseRunestone();
					// Loose isAtMine includes the west-73 landing — only drop the target when
					// actually next to a runestone.
					if (p != null && stone != null
						&& SceneTracker.distanceTo(stone, p.getWorldLocation()) <= 1)
					{
						return null;
					}
				}
				return sceneTracker.chooseRunestone();
			default:
				return null;
		}
	}

	private Color colorFor(RotationStep step)
	{
		switch (step)
		{
			case GO_ALTAR:
			case CRAFT_FRAGMENTS:
			case CRAFT_REMAINING:
				return resolvedMode.getColor();
			default:
				return step.getColor();
		}
	}

	private RcMode resolveMode()
	{
		if (config.mode() != RcMode.AUTO)
		{
			return config.mode();
		}
		return client.getRealSkillLevel(Skill.RUNECRAFT) >= SOUL_LEVEL ? RcMode.SOUL : RcMode.BLOOD;
	}

	private static String worldHintFor(BloodAltarReach.State altarReach)
	{
		if (altarReach == BloodAltarReach.State.STAND_THEN_CLICK)
		{
			return "Stand Here";
		}
		if (altarReach == BloodAltarReach.State.READY)
		{
			return "Click Here";
		}
		return null;
	}

	private String detailFor(RotationStep step, BloodAltarReach.State altarReach)
	{
		if (altarReach == BloodAltarReach.State.STAND_THEN_CLICK)
		{
			return "Stand Here, then click the Blood Altar";
		}
		if (altarReach == BloodAltarReach.State.READY)
		{
			return "Click the Blood Altar";
		}
		String rune = resolvedMode == RcMode.SOUL ? "soul" : "blood";
		switch (step)
		{
			case MINE_FIRST:
				return "Fill your first inventory";
			case GO_DARK_FIRST:
				return "Click the Dark Altar to venerate all dense blocks";
			case CHISEL_AND_RETURN:
				return "Use chisel on dark blocks while running back to the mine";
			case MINE_SECOND:
				return "Fill your second inventory";
			case GO_DARK_SECOND:
				return "Venerate the second inventory at the Dark Altar";
			case GO_ALTAR:
				return "Carry fragments + dark blocks to the " + rune + " altar";
			case CRAFT_FRAGMENTS:
				return "Click the " + rune + " altar to craft your fragments";
			case CHISEL_AT_ALTAR:
				return "Chisel the remaining dark blocks into fragments";
			case CRAFT_REMAINING:
				return "Click the " + rune + " altar again for the second batch";
			case RETURN_TO_MINE:
				return "Take the shortcut back to the dense essence mine";
			default:
				return step.getLabel();
		}
	}
}
