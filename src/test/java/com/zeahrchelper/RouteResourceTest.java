package com.zeahrchelper;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Test;

/** Checks the committed Route resource, {@code routes.json}, against the Legs and the collision data. */
public class RouteResourceTest
{
	private static final CollisionData COLLISION = CollisionData.load();

	/** How far back along a Route a tile may come close to it again (test d). */
	private static final int LOOK_AHEAD = 15;
	private static final int CLOSE = 4;
	/** Routes allowed to come back close to themselves, each mapped to the reason. None so far. */
	private static final Map<Leg, String> COMES_BACK_EXCEPTIONS = Map.of();

	@Test
	public void generatorOverCommittedCollisionGivesExactlyTheCommittedResource()
	{
		String committed = normalise(readResource());
		String generated = normalise(new RouteGenerator(COLLISION).json());

		assertEquals("routes.json is stale: run ./gradlew generateRoutes", generated, committed);
	}

	@Test
	public void everyWaypointIncludingEachStandTileIsWalkable()
	{
		for (Leg leg : Leg.values())
		{
			for (WorldPoint waypoint : leg.waypoints())
			{
				assertTrue(leg + " waypoint " + waypoint + " is not walkable", COLLISION.isWalkable(waypoint));
			}
		}
	}

	@Test
	public void everyLegCoversAgility1To99InTierRangesWithNoGapsOrOverlaps()
	{
		RouteFile file = parse();
		assertEquals(RouteGenerator.SOURCE, file.source);

		Map<Leg, List<RouteEntry>> byLeg = byLeg(file);
		for (Leg leg : Leg.values())
		{
			List<RouteEntry> entries = byLeg.get(leg);
			assertNotNull(leg + " has no routes", entries);
			int next = 1;
			for (RouteEntry entry : entries)
			{
				assertEquals(leg + " entry starts where the last ended", next, entry.minAgility);
				assertEquals(leg + " entry starts on a tier", entry.minAgility,
					AgilityTier.of(entry.minAgility).getMinAgility());
				assertEquals(leg + " entry ends on a tier", entry.maxAgility,
					AgilityTier.of(entry.maxAgility).getMaxAgility());
				next = entry.maxAgility + 1;
			}
			assertEquals(leg + " covers up to 99", 100, next);
		}
	}

	@Test
	public void neighbouringTiersWithTheSameRouteShareOneEntry()
	{
		for (Map.Entry<Leg, List<RouteEntry>> leg : byLeg(parse()).entrySet())
		{
			List<RouteEntry> entries = leg.getValue();
			for (int i = 1; i < entries.size(); i++)
			{
				assertFalse(leg.getKey() + " entries " + (i - 1) + " and " + i + " are the same Route",
					Arrays.equals(entries.get(i - 1).tiles, entries.get(i).tiles));
			}
		}
	}

	@Test
	public void routesTakeShortcutsOnlyFromTheirTier()
	{
		// Agility 1-48 never hops; Soul's return hops the boulder from 49 on.
		for (RouteEntry entry : parse().routes)
		{
			if (entry.minAgility == 1)
			{
				assertTrue(entry.leg + " tier 1 hops", isAllWalking(entry.points()));
			}
		}
		RouteEntry soul = byLeg(parse()).get(Leg.SOUL_TO_MINE_SOUTH).get(1);
		assertEquals(49, soul.minAgility);
		assertFalse(isAllWalking(soul.points()));
	}

	@Test
	public void everyRouteIsUnbrokenFromTheLegStartToItsStandTile()
	{
		for (RouteEntry entry : parse().routes)
		{
			Leg leg = Leg.valueOf(entry.leg);
			List<WorldPoint> tiles = entry.points();

			assertEquals(leg + " start", leg.start(), tiles.get(0));
			assertEquals(leg + " end", leg.standTile(), tiles.get(tiles.size() - 1));
			for (int i = 1; i < tiles.size(); i++)
			{
				WorldPoint from = tiles.get(i - 1);
				WorldPoint to = tiles.get(i);
				boolean hop = leg.hops(from, to, AgilityTier.of(entry.minAgility))
					&& leg.hops(from, to, AgilityTier.of(entry.maxAgility));
				assertTrue(leg + " " + entry.minAgility + "-" + entry.maxAgility + " step " + from + " -> " + to
					+ " is neither one walkable step nor a hop the Leg names on that tier",
					isWalkableStep(from, to) || hop);
			}
		}
	}

	private static boolean isAllWalking(List<WorldPoint> tiles)
	{
		for (int i = 1; i < tiles.size(); i++)
		{
			if (!isWalkableStep(tiles.get(i - 1), tiles.get(i)))
			{
				return false;
			}
		}
		return true;
	}

	private static boolean isWalkableStep(WorldPoint from, WorldPoint to)
	{
		int dx = to.getX() - from.getX();
		int dy = to.getY() - from.getY();
		boolean oneStep = Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && (dx != 0 || dy != 0);
		return oneStep && COLLISION.canStep(from, dx, dy);
	}

	private static Map<Leg, List<RouteEntry>> byLeg(RouteFile file)
	{
		Map<Leg, List<RouteEntry>> byLeg = new EnumMap<>(Leg.class);
		for (RouteEntry entry : file.routes)
		{
			byLeg.computeIfAbsent(Leg.valueOf(entry.leg), k -> new ArrayList<>()).add(entry);
		}
		return byLeg;
	}

	@Test
	public void noRouteComesBackCloseToItselfFurtherAlong()
	{
		List<String> problems = new ArrayList<>();
		for (RouteEntry entry : parse().routes)
		{
			Leg leg = Leg.valueOf(entry.leg);
			if (COMES_BACK_EXCEPTIONS.containsKey(leg))
			{
				continue;
			}
			List<WorldPoint> tiles = entry.points();
			for (int i = 0; i < tiles.size(); i++)
			{
				for (int j = i + LOOK_AHEAD + 1; j < tiles.size(); j++)
				{
					int distance = chebyshev(tiles.get(i), tiles.get(j));
					if (distance <= CLOSE)
					{
						problems.add(leg + " tile " + j + " " + tiles.get(j) + " is " + distance
							+ " tiles from tile " + i + " " + tiles.get(i));
					}
				}
			}
		}
		if (!problems.isEmpty())
		{
			fail(problems.size() + " close returns:\n" + String.join("\n", problems));
		}
	}

	private static int chebyshev(WorldPoint a, WorldPoint b)
	{
		return Math.max(Math.abs(a.getX() - b.getX()), Math.abs(a.getY() - b.getY()));
	}

	private static RouteFile parse()
	{
		return new Gson().fromJson(readResource(), RouteFile.class);
	}

	private static String readResource()
	{
		try (InputStream in = RouteResourceTest.class.getResourceAsStream(RouteGenerator.RESOURCE))
		{
			assertNotNull("missing " + RouteGenerator.RESOURCE, in);
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException e)
		{
			throw new AssertionError(e);
		}
	}

	/** Git may check text out with CRLF on Windows; the content is what matters. */
	private static String normalise(String json)
	{
		return json.replace("\r", "").trim();
	}

	private static final class RouteFile
	{
		private String source;
		private List<RouteEntry> routes;
	}

	private static final class RouteEntry
	{
		private String leg;
		private int minAgility;
		private int maxAgility;
		private int[] tiles;

		private List<WorldPoint> points()
		{
			List<WorldPoint> points = new ArrayList<>();
			for (int i = 0; i < tiles.length; i += 2)
			{
				points.add(new WorldPoint(tiles[i], tiles[i + 1], 0));
			}
			return points;
		}
	}
}
