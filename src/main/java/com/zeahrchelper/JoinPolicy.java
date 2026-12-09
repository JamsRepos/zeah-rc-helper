package com.zeahrchelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;

/**
 * Decides the Join each tick: the short line that brings a player who is off the Route back onto
 * it at the cursor, without the rest of the line redrawing. A searched Join is kept while the
 * player stays near it, and kept through a failed search; a target outside the loaded scene, or a
 * failure with no Join ever, gives a straight line. The search is passed in, so this needs no
 * client; it only logs, at debug, why a Join fell back.
 */
@Slf4j
final class JoinPolicy
{
	private static final int ON_ROUTE_TILES = 1;
	private static final int KEEP_TILES = 3;

	/** The last good searched Join, or null for none. */
	private List<WorldPoint> kept;
	/** The Route index {@link #kept} leads onto. */
	private int keptTarget;
	/** Where the last search failed, so it isn't run again until the player or the cursor moves. */
	private WorldPoint failedPlayer;
	private int failedCursor;
	/** The last fallback logged, so the same one isn't logged every tick. */
	private String loggedFallback;
	private int loggedCursor;

	/**
	 * The path to draw: the Route from the cursor on, after a Join when the player is off it.
	 *
	 * @param route         the Route's tiles, or a single target tile to draw only a Join to
	 * @param cursor        the player's {@link RouteCursor} index on the Route
	 * @param targetInScene whether the cursor's tile is in the loaded scene, so it can be searched to
	 * @param search        finds a walking path from the first tile to the second, or an empty list
	 */
	List<WorldPoint> path(
		List<WorldPoint> route,
		int cursor,
		WorldPoint player,
		boolean targetInScene,
		BiFunction<WorldPoint, WorldPoint, List<WorldPoint>> search)
	{
		WorldPoint target = route.get(cursor);
		if (player.distanceTo(target) <= ON_ROUTE_TILES)
		{
			reset();
			return route.subList(cursor, route.size());
		}
		if (kept != null && keptTarget >= cursor)
		{
			int nearest = nearest(kept, player);
			if (kept.get(nearest).distanceTo(player) <= KEEP_TILES)
			{
				return joined(kept.subList(nearest, kept.size()), route, keptTarget);
			}
		}
		if (!targetInScene)
		{
			noteFallback("target off-scene, straight line", cursor, player, target);
			return straight(route, cursor, player);
		}
		if (player.equals(failedPlayer) && cursor == failedCursor)
		{
			return fallback(route, cursor, player);
		}
		List<WorldPoint> join = search.apply(player, target);
		if (join.size() < 2)
		{
			failedPlayer = player;
			failedCursor = cursor;
			noteFallback(kept != null ? "search failed, kept Join" : "search failed, straight line",
				cursor, player, target);
			return fallback(route, cursor, player);
		}
		failedPlayer = null;
		loggedFallback = null;
		kept = join;
		keptTarget = cursor;
		return joined(join, route, cursor);
	}

	/** Forgets the kept Join and any failed search, e.g. for a new Route. */
	void reset()
	{
		kept = null;
		failedPlayer = null;
		loggedFallback = null;
	}

	/** Logs why the Join isn't a fresh search, once per reason and cursor so a walk doesn't log every tick. */
	private void noteFallback(String reason, int cursor, WorldPoint player, WorldPoint target)
	{
		if (reason.equals(loggedFallback) && cursor == loggedCursor)
		{
			return;
		}
		loggedFallback = reason;
		loggedCursor = cursor;
		log.debug("Join fallback: {} cursor={} target={} player={}", reason, cursor, target, player);
	}

	/**
	 * After a failed search: the last good Join, even out of date, or a straight line if there's
	 * never been one. An out-of-date Join carries on from the cursor, never back along the Route.
	 */
	private List<WorldPoint> fallback(List<WorldPoint> route, int cursor, WorldPoint player)
	{
		if (kept != null)
		{
			return joined(kept, route, Math.max(keptTarget, cursor));
		}
		return straight(route, cursor, player);
	}

	private static List<WorldPoint> straight(List<WorldPoint> route, int cursor, WorldPoint player)
	{
		return joined(List.of(player, route.get(cursor)), route, cursor);
	}

	/** The index of the tile nearest the player, the furthest along on ties so the line never points back. */
	private static int nearest(List<WorldPoint> tiles, WorldPoint player)
	{
		int best = 0;
		for (int i = 1; i < tiles.size(); i++)
		{
			if (tiles.get(i).distanceTo(player) <= tiles.get(best).distanceTo(player))
			{
				best = i;
			}
		}
		return best;
	}

	/** The Join, then the Route from its target on, without repeating the target tile. */
	private static List<WorldPoint> joined(List<WorldPoint> join, List<WorldPoint> route, int target)
	{
		List<WorldPoint> path = new ArrayList<>(join.size() + route.size() - target);
		path.addAll(join);
		int from = join.get(join.size() - 1).equals(route.get(target)) ? target + 1 : target;
		path.addAll(route.subList(from, route.size()));
		return path;
	}
}
