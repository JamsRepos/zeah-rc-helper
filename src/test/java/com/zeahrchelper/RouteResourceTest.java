package com.zeahrchelper;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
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
			for (WorldPoint waypoint : leg.getWaypoints())
			{
				assertTrue(leg + " waypoint " + waypoint + " is not walkable", COLLISION.isWalkable(waypoint));
			}
		}
	}

	@Test
	public void resourceHoldsOneWalkingRoutePerLeg()
	{
		RouteFile file = parse();
		assertEquals(RouteGenerator.SOURCE, file.source);

		Map<Leg, Integer> counts = new EnumMap<>(Leg.class);
		for (RouteEntry entry : file.routes)
		{
			counts.merge(Leg.valueOf(entry.leg), 1, Integer::sum);
			assertEquals(1, entry.minAgility);
			assertEquals(99, entry.maxAgility);
		}
		for (Leg leg : Leg.values())
		{
			assertEquals(leg + " routes", Integer.valueOf(1), counts.get(leg));
		}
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
				int dx = to.getX() - from.getX();
				int dy = to.getY() - from.getY();
				boolean oneStep = Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && (dx != 0 || dy != 0);
				assertTrue(leg + " step " + from + " -> " + to + " is not one walkable step",
					oneStep && COLLISION.canStep(from, dx, dy));
			}
		}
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
