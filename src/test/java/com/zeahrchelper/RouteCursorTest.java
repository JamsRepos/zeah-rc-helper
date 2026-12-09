package com.zeahrchelper;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class RouteCursorTest
{
	/** East along y 3850 from x 1700 to 1710, then north along x 1710 to y 3860: an L with its corner at index 10. */
	private static final List<WorldPoint> ROUTE = lRoute();

	private final RouteCursor cursor = new RouteCursor();

	@Test
	public void aNewRouteMatchesTheNearestTile()
	{
		// Outside the corner: one tile from the corner (index 10), two from every other tile.
		assertEquals(10, cursor.start(ROUTE, tile(1711, 3849)));
	}

	@Test
	public void aNewRouteMatchesTheLowestIndexWhenTilesAreEquallyNear()
	{
		// Two tiles from each of indices 3 to 7, (1703, 3850) to (1707, 3850).
		assertEquals(3, cursor.start(ROUTE, tile(1705, 3848)));
	}

	@Test
	public void walkingForwardMovesTheCursorForward()
	{
		cursor.start(ROUTE, tile(1700, 3850));

		assertEquals(1, cursor.advance(tile(1701, 3850)));
		assertEquals(2, cursor.advance(tile(1702, 3850)));
		assertEquals(12, cursor.advance(tile(1710, 3852)));
	}

	@Test
	public void steppingBackDoesNotMoveTheCursorBack()
	{
		cursor.start(ROUTE, tile(1705, 3850));

		assertEquals(5, cursor.advance(tile(1702, 3850)));
		assertEquals(5, cursor.advance(tile(1700, 3851)));
	}

	@Test
	public void cuttingACornerJumpsToTheNearestTileAhead()
	{
		cursor.start(ROUTE, tile(1706, 3850));

		// Inside the L beside the north arm: one tile from (1710, 3853) to (1710, 3855), the first is index 13.
		assertEquals(13, cursor.advance(tile(1709, 3854)));
	}

	@Test
	public void aFarOffPlayerMatchesTheNearestTileAhead()
	{
		cursor.start(ROUTE, tile(1703, 3850));

		// Forty tiles north of the route's end: the end is nearest.
		assertEquals(20, cursor.advance(tile(1710, 3900)));
		// Far to the west, the start would be nearest, but it is behind the cursor.
		assertEquals(20, cursor.advance(tile(1600, 3850)));
	}

	private static List<WorldPoint> lRoute()
	{
		List<WorldPoint> route = new ArrayList<>();
		for (int x = 1700; x <= 1710; x++)
		{
			route.add(tile(x, 3850));
		}
		for (int y = 3851; y <= 3860; y++)
		{
			route.add(tile(1710, y));
		}
		return route;
	}

	private static WorldPoint tile(int x, int y)
	{
		return new WorldPoint(x, y, 0);
	}
}
