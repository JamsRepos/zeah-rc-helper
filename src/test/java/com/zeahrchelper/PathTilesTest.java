package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import org.junit.Test;

public class PathTilesTest
{
	private static WorldPoint wp(int x, int y)
	{
		return new WorldPoint(x, y, 0);
	}

	@Test
	public void straightGapBecomesConsecutiveTiles()
	{
		List<WorldPoint> expanded = PathTiles.expand(Arrays.asList(wp(1700, 3850), wp(1705, 3850)));

		assertEquals(Arrays.asList(
			wp(1700, 3850), wp(1701, 3850), wp(1702, 3850),
			wp(1703, 3850), wp(1704, 3850), wp(1705, 3850)), expanded);
	}

	@Test
	public void diagonalThenStraightFillsDeterministically()
	{
		List<WorldPoint> expanded = PathTiles.expand(Arrays.asList(wp(1700, 3850), wp(1704, 3848)));

		assertEquals(Arrays.asList(
			wp(1700, 3850), wp(1701, 3849), wp(1702, 3848),
			wp(1703, 3848), wp(1704, 3848)), expanded);
	}

	@Test
	public void everyNeighbourIsOneStepOrAHop()
	{
		List<WorldPoint> path = Arrays.asList(
			wp(1761, 3860), AgilityShortcut.NORTH_69.getFrom(), AgilityShortcut.NORTH_69.getTo(),
			wp(1740, 3880), wp(1716, 3829));

		List<WorldPoint> expanded = PathTiles.expand(path);

		for (int i = 0; i < expanded.size() - 1; i++)
		{
			WorldPoint a = expanded.get(i);
			WorldPoint b = expanded.get(i + 1);
			assertTrue(a + " -> " + b, chebyshev(a, b) == 1 || AgilityShortcut.hopBetween(a, b));
		}
		assertEquals(path.get(0), expanded.get(0));
		assertEquals(path.get(path.size() - 1), expanded.get(expanded.size() - 1));
	}

	@Test
	public void hopsStayAsOneJump()
	{
		for (AgilityShortcut shortcut : AgilityShortcut.values())
		{
			assertEquals(Arrays.asList(shortcut.getFrom(), shortcut.getTo()),
				PathTiles.expand(Arrays.asList(shortcut.getFrom(), shortcut.getTo())));
			if (shortcut.isBidirectional())
			{
				assertEquals(Arrays.asList(shortcut.getTo(), shortcut.getFrom()),
					PathTiles.expand(Arrays.asList(shortcut.getTo(), shortcut.getFrom())));
			}
		}
	}

	@Test
	public void equalNeighboursAreCollapsed()
	{
		List<WorldPoint> expanded = PathTiles.expand(Arrays.asList(
			wp(1700, 3850), wp(1700, 3850), wp(1702, 3850), wp(1702, 3850)));

		assertEquals(Arrays.asList(wp(1700, 3850), wp(1701, 3850), wp(1702, 3850)), expanded);
	}

	@Test
	public void trivialPathsComeBackUnchanged()
	{
		assertNull(PathTiles.expand(null));

		List<WorldPoint> empty = Collections.emptyList();
		assertSame(empty, PathTiles.expand(empty));

		List<WorldPoint> single = Collections.singletonList(wp(1700, 3850));
		assertSame(single, PathTiles.expand(single));
	}

	@Test
	public void expandedPathComesBackUnchanged()
	{
		List<WorldPoint> once = PathTiles.expand(Arrays.asList(wp(1700, 3850), wp(1710, 3845), wp(1712, 3860)));

		assertEquals(once, PathTiles.expand(new ArrayList<>(once)));
	}

	@Test
	public void planeChangeIsNotFilled()
	{
		WorldPoint upstairs = new WorldPoint(1705, 3850, 1);

		assertEquals(Arrays.asList(wp(1700, 3850), upstairs),
			PathTiles.expand(Arrays.asList(wp(1700, 3850), upstairs)));
	}

	private static int chebyshev(WorldPoint a, WorldPoint b)
	{
		return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
	}
}
