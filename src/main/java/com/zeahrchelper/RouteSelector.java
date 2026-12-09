package com.zeahrchelper;

import java.util.Collections;
import java.util.List;
import lombok.Value;
import net.runelite.api.coords.WorldPoint;

/**
 * Picks the Route to draw for a step: the destination, then among the Legs ending there the one
 * whose Route passes nearest the player, or the one from the Dark Altar when every Route is far off
 * (arriving from outside the Trip). The pick is kept, and re-made only when the step, the
 * destination or the Agility tier changes, so the Leg stays the same for the whole walk.
 */
final class RouteSelector
{
	/** Further than this from every Route, the player is arriving from outside the Trip. */
	private static final int ARRIVAL_TILES = 15;

	private final RouteCatalogue catalogue;

	private Selection last;
	private RotationStep lastStep;
	private AgilityTier lastTier;

	RouteSelector(RouteCatalogue catalogue)
	{
		this.catalogue = catalogue;
	}

	/**
	 * @param runestone the runestone the step heads for ({@link ZeahRcArea#RUNESTONE_SOUTH} or
	 *                  {@link ZeahRcArea#RUNESTONE_NORTH}), or null for the south one
	 * @return the pick, or null when the step has no destination
	 */
	Selection select(RotationStep step, RcMode mode, WorldPoint runestone, WorldPoint player, int baseAgility)
	{
		WorldPoint destination = destination(step, mode, runestone);
		if (destination == null || player == null)
		{
			return null;
		}
		AgilityTier tier = AgilityTier.of(baseAgility);
		if (last != null && step == lastStep && tier == lastTier && destination.equals(last.getDestination()))
		{
			return last;
		}

		Leg best = null;
		List<WorldPoint> bestRoute = Collections.emptyList();
		int bestDistance = Integer.MAX_VALUE;
		for (Leg leg : Leg.values())
		{
			if (!leg.getDestination().equals(destination))
			{
				continue;
			}
			List<WorldPoint> route = catalogue.route(leg, baseAgility);
			int distance = nearestDistance(route, player);
			if (distance < bestDistance)
			{
				bestDistance = distance;
				best = leg;
				bestRoute = route;
			}
		}
		if (bestDistance > ARRIVAL_TILES)
		{
			// Far from every Route, e.g. back from a teleport: the road in passes the Dark Altar,
			// so the Leg from there, however near another Route looks through the rock.
			for (Leg leg : Leg.values())
			{
				if (!leg.getDestination().equals(destination) || !leg.start().equals(ZeahRcArea.DARK_ALTAR))
				{
					continue;
				}
				List<WorldPoint> route = catalogue.route(leg, baseAgility);
				if (!route.isEmpty())
				{
					best = leg;
					bestRoute = route;
				}
			}
		}
		last = new Selection(destination, best, bestRoute);
		lastStep = step;
		lastTier = tier;
		return last;
	}

	/** Forgets the last pick, so the next call picks afresh. */
	void reset()
	{
		last = null;
		lastStep = null;
		lastTier = null;
	}

	/** Where the step walks to: the runestone, the Dark Altar or the mode's altar; null for none. */
	static WorldPoint destination(RotationStep step, RcMode mode, WorldPoint runestone)
	{
		switch (step)
		{
			case MINE_FIRST:
			case MINE_SECOND:
			case CHISEL_AND_RETURN:
			case RETURN_TO_MINE:
				return runestone == null ? ZeahRcArea.RUNESTONE_SOUTH : runestone;
			case GO_DARK_FIRST:
			case GO_DARK_SECOND:
				return ZeahRcArea.DARK_ALTAR;
			case GO_ALTAR:
			case CRAFT_FRAGMENTS:
			case CHISEL_AT_ALTAR:
			case CRAFT_REMAINING:
				return mode == RcMode.SOUL ? ZeahRcArea.SOUL_ALTAR : ZeahRcArea.BLOOD_ALTAR;
			default:
				return null;
		}
	}

	private static int nearestDistance(List<WorldPoint> route, WorldPoint player)
	{
		int nearest = Integer.MAX_VALUE;
		for (WorldPoint tile : route)
		{
			nearest = Math.min(nearest, tile.distanceTo(player));
		}
		return nearest;
	}

	/** The picked destination, and the Leg and its Route; the Leg is null and the Route empty if none was found. */
	@Value
	static class Selection
	{
		WorldPoint destination;
		Leg leg;
		List<WorldPoint> route;
	}
}
