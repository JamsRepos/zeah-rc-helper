package com.zeahrchelper;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RcPathRouterTest
{
	private static final RouteCatalogue CATALOGUE = loadedCatalogue();
	/** Nothing in the loaded scene, so every Join is a straight line. */
	private static final Predicate<WorldPoint> OFF_SCENE = tile -> false;
	private static final RcPathRouter.JoinSearch NO_SEARCH = (from, to, hops) -> fail();

	private final RcPathRouter router = new RcPathRouter(new SceneTracker(null), CATALOGUE);

	@Test
	public void onTheRouteThePathIsTheRouteFromTheCursorToTheEnd()
	{
		List<WorldPoint> route = CATALOGUE.route(Leg.DARK_TO_BLOOD, 99);

		assertEquals(route, goBlood(route.get(0)));
		assertEquals(route.subList(10, route.size()), goBlood(route.get(10)));
	}

	@Test
	public void offTheRouteAStraightJoinLeadsFromThePlayerToTheCursorTile()
	{
		List<WorldPoint> route = CATALOGUE.route(Leg.DARK_TO_BLOOD, 99);
		goBlood(route.get(0));
		WorldPoint offRoute = new WorldPoint(route.get(10).getX(), route.get(10).getY() + 3, 0);

		List<WorldPoint> path = goBlood(offRoute);

		assertEquals(offRoute, path.get(0));
		int k = route.indexOf(path.get(1));
		assertTrue("the Join leads onto the Route", k >= 0);
		assertEquals(route.subList(k, route.size()), path.subList(1, path.size()));
	}

	@Test
	public void withinOneTileOfTheCursorTileThereIsNoJoin()
	{
		List<WorldPoint> route = CATALOGUE.route(Leg.DARK_TO_BLOOD, 99);
		goBlood(route.get(0));
		WorldPoint besideRoute = new WorldPoint(route.get(10).getX(), route.get(10).getY() + 1, 0);

		List<WorldPoint> path = goBlood(besideRoute);

		assertTrue("starts on the Route", route.contains(path.get(0)));
	}

	@Test
	public void noPathIsDrawnWithThePathDisplayOff()
	{
		assertTrue(router.pathTo(ZeahRcArea.DARK_ALTAR, RotationStep.GO_ALTAR, RcMode.BLOOD, null, 99, false, false, OFF_SCENE, NO_SEARCH)
			.isEmpty());
	}

	@Test
	public void noPathIsDrawnForAMiningStepAtTheMine()
	{
		WorldPoint nearMine = new WorldPoint(1756, 3856, 0);
		assertTrue(router.pathTo(nearMine, RotationStep.MINE_FIRST, RcMode.BLOOD, null, 99, true, true, OFF_SCENE, NO_SEARCH).isEmpty());
		assertTrue(router.pathTo(nearMine, RotationStep.MINE_SECOND, RcMode.BLOOD, null, 99, true, true, OFF_SCENE, NO_SEARCH).isEmpty());
		// Chisel and return keep their line inside the loose mine radius, e.g. on the west-73 landing.
		assertFalse(router.pathTo(nearMine, RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, null, 99, true, true, OFF_SCENE, NO_SEARCH)
			.isEmpty());
	}

	@Test
	public void noPathIsDrawnWithinOneTileOfTheDestination()
	{
		assertTrue(router.pathTo(ZeahRcArea.MINE_STAND, RotationStep.RETURN_TO_MINE, RcMode.BLOOD,
			ZeahRcArea.RUNESTONE_SOUTH, 99, true, true, OFF_SCENE, NO_SEARCH).isEmpty());
		assertTrue(router.pathTo(ZeahRcArea.DARK_ALTAR, RotationStep.GO_DARK_FIRST, RcMode.BLOOD,
			null, 99, false, true, OFF_SCENE, NO_SEARCH).isEmpty());
	}

	@Test
	public void besideTheNorthRunestoneAcrossTheRidgeTheLineStillLeadsOverTheScramble()
	{
		// Chiselling finished early, at the Dark Altar side of the north scramble: one tile from the rock.
		WorldPoint scrambleTop = AgilityShortcut.NORTH_69.getTo();

		List<WorldPoint> path = router.pathTo(
			scrambleTop, RotationStep.MINE_SECOND, RcMode.BLOOD, ZeahRcArea.RUNESTONE_NORTH, 69, false, true, OFF_SCENE, NO_SEARCH);

		assertFalse(path.isEmpty());
		// The next click is the scramble, taken from this side.
		AgilityShortcut.Hop hop = AgilityShortcut.firstHop(path, scrambleTop);
		assertEquals(scrambleTop, hop.getFrom());
		assertEquals(AgilityShortcut.NORTH_69.getFrom(), hop.getTo());
		assertEquals(scrambleTop, router.nextClick(RotationStep.MINE_SECOND, null, path, scrambleTop, false).getTile());
	}

	@Test
	public void anEmptyCatalogueDrawsAStraightLineToTheDestination()
	{
		RouteCatalogue empty = new RouteCatalogue(new Gson());
		empty.load(null);
		RcPathRouter fallback = new RcPathRouter(new SceneTracker(null), empty);

		assertEquals(List.of(ZeahRcArea.DARK_ALTAR, ZeahRcArea.SOUL_ALTAR),
			fallback.pathTo(ZeahRcArea.DARK_ALTAR, RotationStep.GO_ALTAR, RcMode.SOUL, null, 99, false, true, OFF_SCENE, NO_SEARCH));
	}

	@Test
	public void theNextClickOnADrawnRouteIsItsFirstShortcut()
	{
		// From 69, the south mine's walk to the Dark Altar takes the north scramble.
		List<WorldPoint> path = router.pathTo(
			ZeahRcArea.MINE_STAND, RotationStep.GO_DARK_FIRST, RcMode.BLOOD, ZeahRcArea.RUNESTONE_SOUTH, 69, false, true, OFF_SCENE, NO_SEARCH);

		RcPathRouter.ClickTarget click = router.nextClick(
			RotationStep.GO_DARK_FIRST, null, path, ZeahRcArea.MINE_STAND, false);

		assertEquals(AgilityShortcut.NORTH_69.getFrom(), click.getTile());
	}

	@Test
	public void standThenClickDrawsOnlyAJoinToTheApproachTile()
	{
		WorldPoint between = new WorldPoint(1720, 3880, 0);
		List<WorldPoint> searched = List.of(ZeahRcArea.DARK_ALTAR, between, ZeahRcArea.DARK_APPROACH);

		assertEquals(searched, router.joinTo(ZeahRcArea.DARK_ALTAR, ZeahRcArea.DARK_APPROACH, true,
			tile -> true, (from, to, hops) -> searched));
	}

	@Test
	public void standThenClickDrawsAStraightJoinToAnOffSceneApproachTile()
	{
		assertEquals(List.of(ZeahRcArea.DARK_ALTAR, ZeahRcArea.DARK_APPROACH),
			router.joinTo(ZeahRcArea.DARK_ALTAR, ZeahRcArea.DARK_APPROACH, true, OFF_SCENE, NO_SEARCH));
		assertTrue(router.joinTo(ZeahRcArea.DARK_APPROACH, ZeahRcArea.DARK_APPROACH, true, OFF_SCENE, NO_SEARCH)
			.isEmpty());
		assertTrue(router.joinTo(ZeahRcArea.DARK_ALTAR, ZeahRcArea.DARK_APPROACH, false, OFF_SCENE, NO_SEARCH)
			.isEmpty());
	}

	@Test
	public void offTheRouteInTheSceneTheJoinIsSearchedWithTheLegsShortcutsForTheTier()
	{
		// The south mine's walk to the Dark Altar takes the north scramble from 69.
		List<WorldPoint> route = CATALOGUE.route(Leg.MINE_SOUTH_TO_DARK, 69);
		WorldPoint offRoute = new WorldPoint(route.get(0).getX() + 3, route.get(0).getY(), 0);
		List<List<Pathfinder.Transport>> searchedWith = new ArrayList<>();

		router.pathTo(offRoute, RotationStep.GO_DARK_FIRST, RcMode.BLOOD, ZeahRcArea.RUNESTONE_SOUTH, 69, false, true,
			tile -> true, (from, to, hops) ->
			{
				searchedWith.add(hops);
				return List.of(from, to);
			});

		assertEquals(1, searchedWith.size());
		List<Pathfinder.Transport> hops = searchedWith.get(0);
		assertEquals(1, hops.size());
		assertEquals(AgilityShortcut.NORTH_69.getFrom(), hops.get(0).from);
		assertEquals(AgilityShortcut.NORTH_69.getTo(), hops.get(0).to);
	}

	@Test
	public void insideTheMineTheLineToTheOtherRunestoneIsTheSearchedPath()
	{
		WorldPoint south = ZeahRcArea.MINE_STAND;
		List<WorldPoint> searched = List.of(south, new WorldPoint(1755, 3865, 0), ZeahRcArea.RUNESTONE_NORTH);

		assertEquals(searched, router.insideMine(south, ZeahRcArea.RUNESTONE_NORTH, true, (from, to) -> searched));
	}

	@Test
	public void insideTheMineAFailedSearchDrawsAStraightLine()
	{
		assertEquals(List.of(ZeahRcArea.MINE_STAND, ZeahRcArea.RUNESTONE_NORTH),
			router.insideMine(ZeahRcArea.MINE_STAND, ZeahRcArea.RUNESTONE_NORTH, true, (from, to) -> List.of()));
	}

	@Test
	public void insideTheMineNoLineIsDrawnWithoutARunestoneOrWithTheDisplayOff()
	{
		// No runestone: the player is mining, or both are depleted.
		assertTrue(router.insideMine(ZeahRcArea.MINE_STAND, null, true, (from, to) -> fail()).isEmpty());
		assertTrue(router.insideMine(ZeahRcArea.MINE_STAND, ZeahRcArea.RUNESTONE_NORTH, false, (from, to) -> fail())
			.isEmpty());
	}

	private static List<WorldPoint> fail()
	{
		throw new AssertionError("searched when no line should be drawn");
	}

	private List<WorldPoint> goBlood(WorldPoint player)
	{
		return router.pathTo(player, RotationStep.GO_ALTAR, RcMode.BLOOD, null, 99, false, true, OFF_SCENE, NO_SEARCH);
	}

	private static RouteCatalogue loadedCatalogue()
	{
		RouteCatalogue catalogue = new RouteCatalogue(new Gson());
		catalogue.load();
		return catalogue;
	}

	@Test
	public void nextClickDoesNotInventAShortcutWhenPathHasNoHop()
	{
		WorldPoint player = ZeahRcArea.MINE_STAND;
		List<WorldPoint> path = Arrays.asList(player, new WorldPoint(1750, 3860, 0), ZeahRcArea.DARK_ALTAR);

		RcPathRouter.ClickTarget click = router.nextClick(
			RotationStep.GO_DARK_FIRST, null, path, player, true);

		assertNull(click.getObject());
		assertNull(click.getTile());
		assertNull(AgilityShortcut.firstHop(path, player));
	}

	@Test
	public void nextClickFallsBackToFirstHopStandTileWhenObjectMissing()
	{
		WorldPoint player = new WorldPoint(1761, 3868, 0);
		List<WorldPoint> path = Arrays.asList(
			player,
			AgilityShortcut.NORTH_69.getFrom(),
			AgilityShortcut.NORTH_69.getTo(),
			ZeahRcArea.DARK_ALTAR);

		RcPathRouter.ClickTarget click = router.nextClick(
			RotationStep.GO_DARK_FIRST, null, path, player, true);

		assertNull(click.getObject());
		assertEquals(AgilityShortcut.NORTH_69.getFrom(), click.getTile());
	}

	@Test
	public void nextClickUsesFirstHopWhenTwoHopsRemain()
	{
		WorldPoint player = new WorldPoint(1776, 3888, 0);
		List<WorldPoint> path = Arrays.asList(
			player,
			AgilityShortcut.BOULDER_49.getFrom(),
			AgilityShortcut.BOULDER_49.getTo(),
			AgilityShortcut.NORTH_69.getFrom(),
			AgilityShortcut.NORTH_69.getTo());

		RcPathRouter.ClickTarget click = router.nextClick(
			RotationStep.RETURN_TO_MINE, null, path, player, false);

		assertEquals(AgilityShortcut.BOULDER_49.getFrom(), click.getTile());
	}

	@Test
	public void chiselAndIdleHaveNoShortcutClick()
	{
		List<WorldPoint> path = Arrays.asList(
			AgilityShortcut.NORTH_69.getFrom(),
			AgilityShortcut.NORTH_69.getTo());
		assertNull(router.nextClick(RotationStep.CHISEL_AT_ALTAR, null, path, ZeahRcArea.DARK_ALTAR, false).getTile());
		assertNull(router.nextClick(RotationStep.IDLE, null, path, ZeahRcArea.MINE_STAND, true).getTile());
	}
}
