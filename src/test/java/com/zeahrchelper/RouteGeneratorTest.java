package com.zeahrchelper;

import java.util.List;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RouteGeneratorTest
{
	private static final CollisionData COLLISION = CollisionData.load();
	private final RouteGenerator generator = new RouteGenerator(COLLISION);

	@Test
	public void walksTheOpenRowSouthOfTheBloodAltar()
	{
		List<WorldPoint> tiles = generator.walk(List.of(
			new WorldPoint(1713, 3826, 0),
			new WorldPoint(1717, 3826, 0)));

		assertEquals(List.of(
			new WorldPoint(1713, 3826, 0),
			new WorldPoint(1714, 3826, 0),
			new WorldPoint(1715, 3826, 0),
			new WorldPoint(1716, 3826, 0),
			new WorldPoint(1717, 3826, 0)), tiles);
	}

	@Test
	public void goesAroundTheBloodAltarRatherThanThroughIt()
	{
		WorldPoint south = ZeahRcArea.BLOOD_ALTAR_STAND;
		WorldPoint north = new WorldPoint(1717, 3832, 0);

		List<WorldPoint> tiles = generator.walk(List.of(south, north));

		assertEquals(south, tiles.get(0));
		assertEquals(north, tiles.get(tiles.size() - 1));
		for (WorldPoint tile : tiles)
		{
			assertTrue(tile + " is not walkable", COLLISION.isWalkable(tile));
		}
		// Straight through would be 5 tiles; around the 4x4 footprint is longer.
		assertTrue(tiles.size() > 6);
	}

	@Test
	public void joinsWaypointsWithoutRepeatingTheTileBetweenThem()
	{
		WorldPoint a = new WorldPoint(1713, 3826, 0);
		WorldPoint b = new WorldPoint(1715, 3826, 0);
		WorldPoint c = new WorldPoint(1717, 3826, 0);

		List<WorldPoint> tiles = generator.walk(List.of(a, b, c));

		assertEquals(5, tiles.size());
		assertEquals(c, tiles.get(4));
	}

	@Test(expected = IllegalStateException.class)
	public void failsLoudlyWhenAGapCannotBeWalked()
	{
		// Inside the Blood Altar's footprint: blocked, so nothing reaches it.
		generator.walk(List.of(ZeahRcArea.BLOOD_ALTAR_STAND, new WorldPoint(1717, 3830, 0)));
	}

	@Test
	public void sameInputGivesTheSameRoute()
	{
		assertEquals(generator.route(Leg.DARK_TO_BLOOD), new RouteGenerator(COLLISION).route(Leg.DARK_TO_BLOOD));
	}
}
