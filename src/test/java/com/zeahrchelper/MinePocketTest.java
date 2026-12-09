package com.zeahrchelper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Test;

/** Checks {@link ZeahRcArea#isInMinePocket} against the collision data. */
public class MinePocketTest
{
	private static final int MINE_RADIUS = 10;

	@Test
	public void thePocketIsExactlyTheTilesNearTheRunestonesWalkableFromTheStandWithoutLeavingThem()
	{
		CollisionData collision = CollisionData.load();
		Set<WorldPoint> pocket = walkableFromStandWithinRadius(collision);

		List<String> wrong = new ArrayList<>();
		for (int x = ZeahRcArea.RUNESTONE_SOUTH.getX() - MINE_RADIUS; x <= ZeahRcArea.RUNESTONE_SOUTH.getX() + MINE_RADIUS; x++)
		{
			for (int y = ZeahRcArea.RUNESTONE_SOUTH.getY() - MINE_RADIUS; y <= ZeahRcArea.RUNESTONE_NORTH.getY() + MINE_RADIUS; y++)
			{
				WorldPoint tile = new WorldPoint(x, y, 0);
				if (nearARunestone(tile) && collision.isWalkable(tile)
					&& ZeahRcArea.isInMinePocket(tile) != pocket.contains(tile))
				{
					wrong.add(tile + (pocket.contains(tile) ? " is in the pocket" : " is outside the pocket"));
				}
			}
		}
		if (!wrong.isEmpty())
		{
			fail(String.join("\n", wrong));
		}
	}

	@Test
	public void theNorthScrambleSplitsThePocketFromTheDarkAltarSide()
	{
		assertTrue(ZeahRcArea.isInMinePocket(AgilityShortcut.NORTH_69.getFrom()));
		assertFalse(ZeahRcArea.isInMinePocket(AgilityShortcut.NORTH_69.getTo()));
		assertTrue(ZeahRcArea.isInMinePocket(AgilityShortcut.WEST_73.getTo()));
		assertFalse(ZeahRcArea.isInMinePocket(ZeahRcArea.DARK_ALTAR));
	}

	private static Set<WorldPoint> walkableFromStandWithinRadius(CollisionData collision)
	{
		Set<WorldPoint> seen = new HashSet<>();
		ArrayDeque<WorldPoint> queue = new ArrayDeque<>();
		seen.add(ZeahRcArea.MINE_STAND);
		queue.add(ZeahRcArea.MINE_STAND);
		while (!queue.isEmpty())
		{
			WorldPoint tile = queue.poll();
			for (int dx = -1; dx <= 1; dx++)
			{
				for (int dy = -1; dy <= 1; dy++)
				{
					WorldPoint next = new WorldPoint(tile.getX() + dx, tile.getY() + dy, 0);
					if ((dx != 0 || dy != 0) && nearARunestone(next) && !seen.contains(next)
						&& collision.canStep(tile, dx, dy))
					{
						seen.add(next);
						queue.add(next);
					}
				}
			}
		}
		return seen;
	}

	private static boolean nearARunestone(WorldPoint tile)
	{
		return tile.distanceTo(ZeahRcArea.RUNESTONE_SOUTH) <= MINE_RADIUS
			|| tile.distanceTo(ZeahRcArea.RUNESTONE_NORTH) <= MINE_RADIUS;
	}
}
