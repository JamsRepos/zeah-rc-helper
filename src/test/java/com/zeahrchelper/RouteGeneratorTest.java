package com.zeahrchelper;

import java.util.List;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
	public void everyShortcutALegTakesShortensItsWalk()
	{
		for (Leg leg : Leg.values())
		{
			for (AgilityTier tier : AgilityTier.values())
			{
				int steps = generator.route(leg, tier).size();
				for (Leg.Stop stop : leg.getStops())
				{
					if (stop.getShortcut() == null || !stop.usedOn(tier))
					{
						continue;
					}
					int walked = generator.route(leg, tier, Set.of(stop.getShortcut())).size();
					assertTrue(leg + " on " + tier + ": " + stop.getShortcut() + " gives " + steps
						+ " tiles, walking past it " + walked, steps < walked);
				}
			}
		}
	}

	@Test
	public void belowAShortcutsTierTheRouteWalksPastIt()
	{
		List<WorldPoint> tier1 = generator.route(Leg.SOUL_TO_MINE_SOUTH, AgilityTier.TIER_1);
		List<WorldPoint> tier2 = generator.route(Leg.SOUL_TO_MINE_SOUTH, AgilityTier.TIER_2);

		assertFalse(containsHop(tier1, AgilityShortcut.BOULDER_49.getFrom(), AgilityShortcut.BOULDER_49.getTo()));
		assertTrue(containsHop(tier2, AgilityShortcut.BOULDER_49.getFrom(), AgilityShortcut.BOULDER_49.getTo()));
	}

	@Test
	public void aShortcutTakenUntilAnotherIsReplacedOnItsTier()
	{
		AgilityShortcut east = AgilityShortcut.EAST_52;
		AgilityShortcut north = AgilityShortcut.NORTH_69;
		List<WorldPoint> tier3 = generator.route(Leg.SOUL_TO_MINE_SOUTH, AgilityTier.TIER_3);
		List<WorldPoint> tier4 = generator.route(Leg.SOUL_TO_MINE_SOUTH, AgilityTier.TIER_4);

		assertTrue(containsHop(tier3, east.getTo(), east.getFrom()));
		assertFalse(containsHop(tier4, east.getTo(), east.getFrom()));
		assertTrue(containsHop(tier4, north.getTo(), north.getFrom()));
	}

	private static boolean containsHop(List<WorldPoint> tiles, WorldPoint from, WorldPoint to)
	{
		for (int i = 1; i < tiles.size(); i++)
		{
			if (tiles.get(i - 1).equals(from) && tiles.get(i).equals(to))
			{
				return true;
			}
		}
		return false;
	}

	@Test
	public void sameInputGivesTheSameRoute()
	{
		assertEquals(generator.route(Leg.SOUL_TO_MINE_SOUTH, AgilityTier.TIER_5),
			new RouteGenerator(COLLISION).route(Leg.SOUL_TO_MINE_SOUTH, AgilityTier.TIER_5));
	}
}
