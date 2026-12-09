package com.zeahrchelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiFunction;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class JoinPolicyTest
{
	/** A straight east-west Route of 21 tiles. */
	private static final List<WorldPoint> ROUTE = route();

	private final JoinPolicy policy = new JoinPolicy();
	private final FakeSearch search = new FakeSearch();

	@Test
	public void onTheRouteThereIsNoJoin()
	{
		List<WorldPoint> path = policy.path(ROUTE, 5, at(5, 1), true, search);

		assertEquals(ROUTE.subList(5, ROUTE.size()), path);
		assertEquals(0, search.calls);
	}

	@Test
	public void anOffSceneTargetGivesAStraightLineWithNoSearch()
	{
		List<WorldPoint> path = policy.path(ROUTE, 5, at(5, 30), false, search);

		assertEquals(at(5, 30), path.get(0));
		assertEquals(ROUTE.subList(5, ROUTE.size()), path.subList(1, path.size()));
		assertEquals(0, search.calls);
	}

	@Test
	public void offTheRouteTheJoinIsSearchedAndLeadsOntoIt()
	{
		search.results.add(column(5, 6));

		List<WorldPoint> path = policy.path(ROUTE, 5, at(5, 6), true, search);

		assertEquals(1, search.calls);
		assertEquals(join(column(5, 6), 5), path);
	}

	@Test
	public void twoTilesOffAKeptJoinItIsKeptFromItsTileNearestThePlayer()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);

		// Join tiles (5, 6) down to (5, 2) are all 2 tiles away: ties go to the furthest along.
		List<WorldPoint> path = policy.path(ROUTE, 5, at(7, 4), true, search);

		assertEquals(1, search.calls);
		assertEquals(join(column(5, 2), 5), path);
	}

	@Test
	public void fourTilesOffTheKeptJoinItIsSearchedAgain()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);
		policy.path(ROUTE, 5, at(7, 6), true, search);
		assertEquals("2 tiles off: kept", 1, search.calls);
		search.results.add(List.of(at(9, 6), at(5, 0)));

		List<WorldPoint> path = policy.path(ROUTE, 5, at(9, 6), true, search);

		assertEquals(2, search.calls);
		assertEquals(join(List.of(at(9, 6), at(5, 0)), 5), path);
	}

	@Test
	public void backOnTheRouteTheKeptJoinIsForgotten()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);
		policy.path(ROUTE, 5, at(5, 1), true, search);

		// Beside where the old Join ran, but it was forgotten on the Route.
		policy.path(ROUTE, 5, at(6, 4), true, search);

		assertEquals(2, search.calls);
	}

	@Test
	public void anOffSceneTargetGivesAStraightLineEvenWithAKeptJoin()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);

		List<WorldPoint> path = policy.path(ROUTE, 5, at(10, 6), false, search);

		assertEquals(1, search.calls);
		assertEquals(at(10, 6), path.get(0));
		assertEquals(ROUTE.subList(5, ROUTE.size()), path.subList(1, path.size()));
	}

	@Test
	public void aKeptJoinBehindTheCursorAfterAFailedSearchNeverLeadsBackAlongTheRoute()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);

		List<WorldPoint> path = policy.path(ROUTE, 8, at(8, 6), true, search);

		assertEquals(2, search.calls);
		List<WorldPoint> expected = new ArrayList<>(column(5, 6));
		expected.addAll(ROUTE.subList(8, ROUTE.size()));
		assertEquals(expected, path);
	}

	@Test
	public void aKeptJoinWhoseTargetIsBehindTheCursorIsSearchedAgain()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);
		search.results.add(column(6, 5));

		// Still beside the kept Join, but the cursor has moved past the tile it leads onto.
		List<WorldPoint> path = policy.path(ROUTE, 6, at(6, 5), true, search);

		assertEquals(2, search.calls);
		assertEquals(join(column(6, 5), 6), path);
	}

	@Test
	public void aFailedSearchWithAKeptJoinGivesTheKeptJoin()
	{
		search.results.add(column(5, 6));
		policy.path(ROUTE, 5, at(5, 6), true, search);

		// Too far from the kept Join to keep it, and the new search fails.
		List<WorldPoint> path = policy.path(ROUTE, 5, at(10, 6), true, search);

		assertEquals(2, search.calls);
		assertEquals(join(column(5, 6), 5), path);
	}

	@Test
	public void aFailedSearchWithNoJoinEverGivesAStraightLine()
	{
		List<WorldPoint> path = policy.path(ROUTE, 5, at(5, 6), true, search);

		assertEquals(1, search.calls);
		assertEquals(at(5, 6), path.get(0));
		assertEquals(ROUTE.subList(5, ROUTE.size()), path.subList(1, path.size()));
	}

	@Test
	public void afterAFailureThereIsNoNewSearchUntilThePlayerOrTheCursorMoves()
	{
		policy.path(ROUTE, 5, at(5, 6), true, search);
		List<WorldPoint> again = policy.path(ROUTE, 5, at(5, 6), true, search);

		assertEquals(1, search.calls);
		assertEquals(at(5, 6), again.get(0));

		policy.path(ROUTE, 5, at(5, 7), true, search);
		assertEquals("the player moved", 2, search.calls);

		policy.path(ROUTE, 6, at(5, 7), true, search);
		assertEquals("the cursor moved", 3, search.calls);
	}

	private static WorldPoint at(int x, int y)
	{
		return new WorldPoint(3200 + x, 3200 + y, 0);
	}

	/** A searched Join walking south from (x, top) onto the Route tile at x. */
	private static List<WorldPoint> column(int x, int top)
	{
		List<WorldPoint> tiles = new ArrayList<>();
		for (int y = top; y >= 0; y--)
		{
			tiles.add(at(x, y));
		}
		return tiles;
	}

	/** The drawn path: the Join, then the Route after the tile it lands on. */
	private static List<WorldPoint> join(List<WorldPoint> join, int target)
	{
		List<WorldPoint> path = new ArrayList<>(join);
		path.addAll(ROUTE.subList(target + 1, ROUTE.size()));
		return path;
	}

	private static List<WorldPoint> route()
	{
		List<WorldPoint> tiles = new ArrayList<>();
		for (int x = 0; x <= 20; x++)
		{
			tiles.add(at(x, 0));
		}
		return List.copyOf(tiles);
	}

	/** Answers with the next queued result, or a failed search when none is queued. */
	private static final class FakeSearch implements BiFunction<WorldPoint, WorldPoint, List<WorldPoint>>
	{
		private final List<List<WorldPoint>> results = new ArrayList<>();
		private int calls;

		@Override
		public List<WorldPoint> apply(WorldPoint from, WorldPoint to)
		{
			calls++;
			return results.isEmpty() ? Collections.emptyList() : results.remove(0);
		}
	}
}
