package com.zeahrchelper;

import java.util.List;
import net.runelite.api.coords.WorldPoint;

/**
 * The player's position along a Route: the index of the Route tile matched to them. It only ever
 * moves forward, so the drawn line never points back to a part already passed.
 */
final class RouteCursor
{
	private List<WorldPoint> route = List.of();
	private int index;

	/** Matches a new Route: the nearest tile to the player, the lowest index on ties. */
	int start(List<WorldPoint> route, WorldPoint player)
	{
		this.route = route;
		index = nearestFrom(0, player);
		return index;
	}

	/** Matches the player on the same Route: the nearest tile from the cursor to the end, the lowest index on ties. */
	int advance(WorldPoint player)
	{
		index = nearestFrom(index, player);
		return index;
	}

	private int nearestFrom(int from, WorldPoint player)
	{
		int best = from;
		int bestDistance = Integer.MAX_VALUE;
		for (int i = from; i < route.size(); i++)
		{
			int distance = route.get(i).distanceTo(player);
			if (distance < bestDistance)
			{
				bestDistance = distance;
				best = i;
			}
		}
		return best;
	}
}
