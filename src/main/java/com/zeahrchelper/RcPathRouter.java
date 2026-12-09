package com.zeahrchelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Value;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;

/**
 * Turns the step into the path to draw: the fixed Route the {@link RouteSelector} picks, from the
 * player's {@link RouteCursor} position to its end, after a {@link JoinPolicy Join} from the player
 * when they're off it. Runs once per game tick.
 */
@Slf4j
@Singleton
public class RcPathRouter
{
	private static final int AT_TARGET_TILES = 1;

	private final SceneTracker sceneTracker;
	private final RouteSelector selector;
	private final RouteCursor cursor = new RouteCursor();
	private final JoinPolicy routeJoin = new JoinPolicy();
	/** The Join to {@link ZeahRcArea#DARK_APPROACH}, drawn alone with no Route. */
	private final JoinPolicy approachJoin = new JoinPolicy();

	/** The pick the cursor is matched against; a different one is a new Route. */
	private RouteSelector.Selection cursorSelection;

	/** The last line inside the mine, and the tiles it was searched between. */
	private List<WorldPoint> minePath = Collections.emptyList();
	private WorldPoint minePlayer;
	private WorldPoint mineRunestone;

	@Inject
	RcPathRouter(SceneTracker sceneTracker, RouteCatalogue catalogue)
	{
		this.sceneTracker = sceneTracker;
		this.selector = new RouteSelector(catalogue);
	}

	/** Finds a walking path in the loaded scene, or an empty list; may take the given hops. */
	interface JoinSearch
	{
		List<WorldPoint> find(WorldPoint from, WorldPoint to, List<Pathfinder.Transport> transports);
	}

	void reset()
	{
		resetRoute();
		approachJoin.reset();
	}

	private void resetRoute()
	{
		selector.reset();
		cursorSelection = null;
		routeJoin.reset();
	}

	/**
	 * The path for the step, or an empty list when none is drawn: the path display is off, a
	 * mining step at the mine, or the player within a tile of the destination.
	 *
	 * @param runestone    the runestone the step heads for, or null for the south one
	 * @param baseAgility  the player's base Agility level, never the boosted one
	 * @param inMinePocket whether the player is inside the mine pocket ({@link ZeahRcArea#isInMinePocket})
	 * @param inScene      whether a tile is in the loaded scene, so a Join can be searched to it
	 * @param search       the Join search
	 */
	List<WorldPoint> pathTo(
		WorldPoint player,
		RotationStep step,
		RcMode mode,
		WorldPoint runestone,
		int baseAgility,
		boolean inMinePocket,
		boolean showPath,
		Predicate<WorldPoint> inScene,
		JoinSearch search)
	{
		approachJoin.reset();
		boolean mining = step == RotationStep.MINE_FIRST || step == RotationStep.MINE_SECOND;
		if (!showPath || player == null || mining && inMinePocket)
		{
			resetRoute();
			return Collections.emptyList();
		}

		RouteSelector.Selection selection = selector.select(step, mode, runestone, player, baseAgility);
		if (selection == null)
		{
			resetRoute();
			return Collections.emptyList();
		}
		// The north runestone is beside the Dark Altar end of the north scramble, so a runestone
		// counts as reached only from inside the mine pocket.
		boolean toRunestone = ZeahRcArea.RUNESTONES.contains(selection.getDestination());
		if (player.distanceTo(selection.getDestination()) <= AT_TARGET_TILES && (!toRunestone || inMinePocket))
		{
			return Collections.emptyList();
		}

		List<WorldPoint> route = selection.getRoute();
		if (selection != cursorSelection)
		{
			log.debug("Route picked: step={} destination={} leg={} agility={} tiles={} player={}",
				step, selection.getDestination(), selection.getLeg(), baseAgility, route.size(), player);
		}
		if (route.isEmpty())
		{
			cursorSelection = selection;
			return straightTo(player, selection.getDestination(), true);
		}
		int from;
		if (selection == cursorSelection)
		{
			from = cursor.advance(player);
		}
		else
		{
			routeJoin.reset();
			from = cursor.start(route, player);
		}
		cursorSelection = selection;

		List<Pathfinder.Transport> hops = selection.getLeg().transports(AgilityTier.of(baseAgility));
		List<WorldPoint> path = routeJoin.path(route, from, player, inScene.test(route.get(from)),
			(start, end) -> search.find(start, end, hops));
		return path.size() < 2 ? Collections.emptyList() : path;
	}

	/**
	 * Only a Join to {@code target}, with no Route: e.g. to {@link ZeahRcArea#DARK_APPROACH} before
	 * the Blood Altar click. Empty with the display off or within a tile of the target.
	 */
	List<WorldPoint> joinTo(
		WorldPoint player,
		WorldPoint target,
		boolean showPath,
		Predicate<WorldPoint> inScene,
		JoinSearch search)
	{
		resetRoute();
		if (!showPath || player == null || target == null)
		{
			approachJoin.reset();
			return Collections.emptyList();
		}
		List<WorldPoint> path = approachJoin.path(List.of(target), 0, player, inScene.test(target),
			(start, end) -> search.find(start, end, Collections.emptyList()));
		return path.size() < 2 ? Collections.emptyList() : path;
	}

	/**
	 * The line inside the mine to the runestone to mine next, e.g. across to the other one when the
	 * first depletes. No Leg runs between the runestones, so this is a short scene search; a failed
	 * search draws a straight line. The search runs again only when the player or the runestone moves.
	 *
	 * @param runestone the runestone to mine, or null for none (mining now, or both depleted)
	 * @param search    finds a walking path from the first tile to the second, or an empty list
	 */
	List<WorldPoint> insideMine(
		WorldPoint player,
		WorldPoint runestone,
		boolean showPath,
		BiFunction<WorldPoint, WorldPoint, List<WorldPoint>> search)
	{
		reset();
		if (!showPath || player == null || runestone == null || player.distanceTo(runestone) <= AT_TARGET_TILES)
		{
			minePath = Collections.emptyList();
			return minePath;
		}
		if (!player.equals(minePlayer) || !runestone.equals(mineRunestone))
		{
			List<WorldPoint> found = search.apply(player, runestone);
			minePath = found.size() < 2 ? straightTo(player, runestone, true) : found;
			minePlayer = player;
			mineRunestone = runestone;
		}
		return minePath;
	}

	/** A straight line from the player to {@code target}; empty with the display off or within a tile of it. */
	List<WorldPoint> straightTo(WorldPoint player, WorldPoint target, boolean showPath)
	{
		if (!showPath || player == null || target == null || player.distanceTo(target) <= AT_TARGET_TILES)
		{
			return Collections.emptyList();
		}
		return List.of(player, target);
	}

	/** @param inMinePocket whether the player is inside the mine pocket ({@link ZeahRcArea#isInMinePocket}) */
	ClickTarget nextClick(
		RotationStep step,
		TileObject destination,
		List<WorldPoint> path,
		WorldPoint player,
		boolean inMinePocket)
	{
		if (step == RotationStep.CHISEL_AT_ALTAR || step == RotationStep.IDLE)
		{
			return ClickTarget.none();
		}
		if (player == null)
		{
			return ClickTarget.of(destination, null);
		}
		if (destination == null && needsRunestone(step) && inMinePocket)
		{
			return ClickTarget.none();
		}
		// As in pathTo: beside the north runestone across the ridge, the scramble is next, not the rock.
		if (destination != null && SceneTracker.distanceTo(destination, player) <= AT_TARGET_TILES
			&& (!needsRunestone(step) || inMinePocket))
		{
			return ClickTarget.of(destination, null);
		}

		AgilityShortcut.Hop hop = AgilityShortcut.firstHop(path, player);
		if (hop != null)
		{
			TileObject shortcut = objectForHop(hop);
			if (shortcut != null)
			{
				return ClickTarget.of(shortcut, null);
			}
			return ClickTarget.of(null, hop.getFrom());
		}
		return ClickTarget.of(destination, null);
	}

	static boolean needsRunestone(RotationStep step)
	{
		return step == RotationStep.MINE_FIRST
			|| step == RotationStep.MINE_SECOND
			|| step == RotationStep.RETURN_TO_MINE
			|| step == RotationStep.CHISEL_AND_RETURN;
	}

	static List<Pathfinder.Transport> transports(
		int agility,
		RotationStep step,
		WorldPoint player,
		RcMode mode,
		boolean atMine)
	{
		List<Pathfinder.Transport> out = new ArrayList<>();
		for (AgilityShortcut shortcut : AgilityShortcut.values())
		{
			if (!shortcut.enabled(agility, step, player, mode, atMine))
			{
				continue;
			}
			out.add(new Pathfinder.Transport(shortcut.getFrom(), shortcut.getTo()));
			if (shortcut.isBidirectional())
			{
				out.add(new Pathfinder.Transport(shortcut.getTo(), shortcut.getFrom()));
			}
		}
		return out;
	}

	static boolean useSoulApproach(RotationStep step, WorldPoint start, RcMode mode, boolean atMine)
	{
		if (step != RotationStep.GO_ALTAR || mode != RcMode.SOUL || start == null || atMine)
		{
			return false;
		}
		return start.getY() >= 3875 && start.getX() <= 1796;
	}

	static boolean useBloodApproach(RotationStep step, WorldPoint start, RcMode mode)
	{
		if (step != RotationStep.GO_ALTAR || mode != RcMode.BLOOD || start == null)
		{
			return false;
		}
		if (start.distanceTo(ZeahRcArea.BLOOD_ALTAR) <= 12)
		{
			return false;
		}
		return start.getX() <= 1745;
	}

	/**
	 * Blood trips reach the Dark Altar via {@link ZeahRcArea#DARK_APPROACH} so the scene
	 * rebuild fires there and keeps the Blood Altar loaded for a long-range click. Off once the
	 * player is within four tiles of the approach tile, which includes standing at the Dark Altar.
	 */
	static boolean useDarkApproach(RotationStep step, WorldPoint start, RcMode mode)
	{
		if (step != RotationStep.GO_DARK_FIRST && step != RotationStep.GO_DARK_SECOND)
		{
			return false;
		}
		if (mode != RcMode.BLOOD || start == null)
		{
			return false;
		}
		return start.distanceTo(ZeahRcArea.DARK_APPROACH) > 4;
	}

	private TileObject objectForHop(AgilityShortcut.Hop hop)
	{
		int id = AgilityShortcut.objectIdForHop(hop.getFrom(), hop.getTo());
		return id < 0 ? null : sceneTracker.objectForShortcutId(id);
	}

	static int firstRemainingWaypoint(WorldPoint start, List<WorldPoint> waypoints)
	{
		if (waypoints == null || waypoints.isEmpty())
		{
			return 0;
		}

		int last = waypoints.size() - 1;
		if (start.distanceTo(waypoints.get(last)) <= 4)
		{
			return waypoints.size();
		}

		int bestSeg = 0;
		int bestDist = start.distanceTo(waypoints.get(0));
		int bestT = 0;

		for (int i = 0; i < waypoints.size() - 1; i++)
		{
			int[] proj = projectOntoSegment(start, waypoints.get(i), waypoints.get(i + 1));
			if (proj[1] < bestDist)
			{
				bestDist = proj[1];
				bestSeg = i;
				bestT = proj[0];
			}
		}

		if (bestSeg == 0 && bestT == 0)
		{
			return 0;
		}
		if (bestT >= 1000 || start.distanceTo(waypoints.get(bestSeg + 1)) <= 4)
		{
			return Math.min(bestSeg + 2, waypoints.size());
		}
		return bestSeg + 1;
	}

	/**
	 * @return {t permille along A→B (0-1000), Chebyshev distance to the segment}
	 */
	static int[] projectOntoSegment(WorldPoint point, WorldPoint a, WorldPoint b)
	{
		int dx = b.getX() - a.getX();
		int dy = b.getY() - a.getY();
		int den = dx * dx + dy * dy;
		if (den == 0)
		{
			return new int[]{0, point.distanceTo(a)};
		}
		long t = (long) (point.getX() - a.getX()) * dx + (long) (point.getY() - a.getY()) * dy;
		if (t <= 0)
		{
			return new int[]{0, point.distanceTo(a)};
		}
		if (t >= den)
		{
			return new int[]{1000, point.distanceTo(b)};
		}
		int px = a.getX() + (int) (t * dx / den);
		int py = a.getY() + (int) (t * dy / den);
		int dist = Math.max(Math.abs(point.getX() - px), Math.abs(point.getY() - py));
		return new int[]{(int) (t * 1000 / den), dist};
	}

	static List<WorldPoint> trimPath(List<WorldPoint> path, WorldPoint start)
	{
		int best = 0;
		int bestDist = Integer.MAX_VALUE;
		for (int i = 0; i < path.size(); i++)
		{
			int dist = path.get(i).distanceTo(start);
			if (dist < bestDist)
			{
				bestDist = dist;
				best = i;
			}
		}
		if (bestDist > AgilityShortcut.PATH_DRIFT_TILES)
		{
			return null;
		}
		if (best == 0)
		{
			return path;
		}
		return new ArrayList<>(path.subList(best, path.size()));
	}

	@Value
	static class ClickTarget
	{
		TileObject object;
		WorldPoint tile;

		static ClickTarget none()
		{
			return new ClickTarget(null, null);
		}

		static ClickTarget of(TileObject object, WorldPoint tile)
		{
			return new ClickTarget(object, tile);
		}
	}
}
