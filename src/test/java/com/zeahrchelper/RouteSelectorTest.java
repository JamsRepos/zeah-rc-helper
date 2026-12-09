package com.zeahrchelper;

import com.google.gson.Gson;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RouteSelectorTest
{
	private static final RouteCatalogue CATALOGUE = loadedCatalogue();
	private static final WorldPoint SOUTH = ZeahRcArea.RUNESTONE_SOUTH;
	private static final WorldPoint NORTH = ZeahRcArea.RUNESTONE_NORTH;
	/** Where the road in from Arceuus enters the area. */
	private static final WorldPoint WEST_EDGE = new WorldPoint(1651, 3878, 0);

	@Test
	public void eachNormalTripStepFromItsLegStartGivesTheLegInTheSpecTable()
	{
		for (AgilityTier tier : AgilityTier.values())
		{
			int agility = tier.getMinAgility();
			for (RcMode mode : new RcMode[]{RcMode.BLOOD, RcMode.SOUL})
			{
				assertLeg(Leg.MINE_SOUTH_TO_DARK, RotationStep.GO_DARK_FIRST, mode, SOUTH, ZeahRcArea.MINE_STAND, agility);
				assertLeg(Leg.MINE_NORTH_TO_DARK, RotationStep.GO_DARK_FIRST, mode, NORTH,
					ZeahRcArea.NORTH_RUNESTONE_STAND, agility);
				assertLeg(Leg.MINE_SOUTH_TO_DARK, RotationStep.GO_DARK_SECOND, mode, SOUTH, ZeahRcArea.MINE_STAND, agility);
				assertLeg(Leg.MINE_NORTH_TO_DARK, RotationStep.GO_DARK_SECOND, mode, NORTH,
					ZeahRcArea.NORTH_RUNESTONE_STAND, agility);
				assertLeg(Leg.DARK_TO_MINE_SOUTH, RotationStep.CHISEL_AND_RETURN, mode, SOUTH, ZeahRcArea.DARK_ALTAR, agility);
				assertLeg(Leg.DARK_TO_MINE_NORTH, RotationStep.CHISEL_AND_RETURN, mode, NORTH, ZeahRcArea.DARK_ALTAR, agility);
			}
			assertLeg(Leg.DARK_TO_BLOOD, RotationStep.GO_ALTAR, RcMode.BLOOD, SOUTH, ZeahRcArea.DARK_ALTAR, agility);
			assertLeg(Leg.DARK_TO_SOUL, RotationStep.GO_ALTAR, RcMode.SOUL, SOUTH, ZeahRcArea.DARK_ALTAR, agility);
			assertLeg(Leg.BLOOD_TO_MINE_SOUTH, RotationStep.RETURN_TO_MINE, RcMode.BLOOD, SOUTH,
				ZeahRcArea.BLOOD_ALTAR_STAND, agility);
			assertLeg(Leg.BLOOD_TO_MINE_NORTH, RotationStep.RETURN_TO_MINE, RcMode.BLOOD, NORTH,
				ZeahRcArea.BLOOD_ALTAR_STAND, agility);
			assertLeg(Leg.SOUL_TO_MINE_SOUTH, RotationStep.RETURN_TO_MINE, RcMode.SOUL, SOUTH,
				ZeahRcArea.SOUL_ALTAR_STAND, agility);
			assertLeg(Leg.SOUL_TO_MINE_NORTH, RotationStep.RETURN_TO_MINE, RcMode.SOUL, NORTH,
				ZeahRcArea.SOUL_ALTAR_STAND, agility);
		}
	}

	@Test
	public void theSameInputEveryTickDoesNotRePick()
	{
		RouteSelector selector = new RouteSelector(CATALOGUE);
		RouteSelector.Selection first = selector.select(
			RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, SOUTH, ZeahRcArea.DARK_ALTAR, 99);

		assertSame(first, selector.select(
			RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, SOUTH, ZeahRcArea.DARK_ALTAR, 99));
		// Wandering over to the Blood Altar, the start of BLOOD_TO_MINE_SOUTH, keeps the Leg.
		assertSame(first, selector.select(
			RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, SOUTH, ZeahRcArea.BLOOD_ALTAR_STAND, 99));
		assertEquals(Leg.DARK_TO_MINE_SOUTH, first.getLeg());
	}

	@Test
	public void aRunestoneFlipMidWalkGivesTheOtherRunestonesLeg()
	{
		RouteSelector selector = new RouteSelector(CATALOGUE);
		WorldPoint midWalk = new WorldPoint(1745, 3873, 0);
		RouteSelector.Selection south = selector.select(
			RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, SOUTH, ZeahRcArea.DARK_ALTAR, 99);
		selector.select(RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, SOUTH, midWalk, 99);

		RouteSelector.Selection north = selector.select(
			RotationStep.CHISEL_AND_RETURN, RcMode.BLOOD, NORTH, midWalk, 99);

		assertEquals(Leg.DARK_TO_MINE_SOUTH, south.getLeg());
		assertEquals(Leg.DARK_TO_MINE_NORTH, north.getLeg());
		assertEquals(CATALOGUE.route(Leg.DARK_TO_MINE_NORTH, 99), north.getRoute());
	}

	@Test
	public void aTierChangeGivesThatTiersRoute()
	{
		RouteSelector selector = new RouteSelector(CATALOGUE);
		RouteSelector.Selection before = selector.select(
			RotationStep.RETURN_TO_MINE, RcMode.SOUL, SOUTH, ZeahRcArea.SOUL_ALTAR_STAND, 48);

		RouteSelector.Selection after = selector.select(
			RotationStep.RETURN_TO_MINE, RcMode.SOUL, SOUTH, ZeahRcArea.SOUL_ALTAR_STAND, 49);

		assertEquals(CATALOGUE.route(Leg.SOUL_TO_MINE_SOUTH, 48), before.getRoute());
		assertEquals(CATALOGUE.route(Leg.SOUL_TO_MINE_SOUTH, 49), after.getRoute());
		assertNotEquals(before.getRoute(), after.getRoute());
	}

	@Test
	public void aLevelWithinTheSameTierDoesNotRePick()
	{
		RouteSelector selector = new RouteSelector(CATALOGUE);
		RouteSelector.Selection first = selector.select(
			RotationStep.RETURN_TO_MINE, RcMode.SOUL, SOUTH, ZeahRcArea.SOUL_ALTAR_STAND, 52);

		assertSame(first, selector.select(
			RotationStep.RETURN_TO_MINE, RcMode.SOUL, SOUTH, ZeahRcArea.SOUL_ALTAR_STAND, 68));
	}

	@Test
	public void aPlayerAtTheBloodAltarOnMineSecondGetsTheBloodReturnLeg()
	{
		for (AgilityTier tier : AgilityTier.values())
		{
			assertLeg(Leg.BLOOD_TO_MINE_SOUTH, RotationStep.MINE_SECOND, RcMode.BLOOD, SOUTH,
				ZeahRcArea.BLOOD_ALTAR_STAND, tier.getMinAgility());
			assertLeg(Leg.BLOOD_TO_MINE_NORTH, RotationStep.MINE_SECOND, RcMode.BLOOD, NORTH,
				ZeahRcArea.BLOOD_ALTAR_STAND, tier.getMinAgility());
		}
	}

	@Test
	public void arrivingFromTheWestEdgeFarFromEveryRouteTakesTheLegFromTheDarkAltar()
	{
		// Back from a teleport at 73+: Blood's Route to the mine takes the west scramble, so every
		// mine Route is 66+ tiles off. The road in passes the Dark Altar, however near the Blood
		// Altar looks through the rock.
		for (int agility : new int[]{73, 99})
		{
			for (RcMode mode : new RcMode[]{RcMode.BLOOD, RcMode.SOUL})
			{
				assertLeg(Leg.DARK_TO_MINE_SOUTH, RotationStep.MINE_FIRST, mode, SOUTH, WEST_EDGE, agility);
				assertLeg(Leg.DARK_TO_MINE_NORTH, RotationStep.MINE_FIRST, mode, NORTH, WEST_EDGE, agility);
				assertLeg(Leg.DARK_TO_MINE_SOUTH, RotationStep.RETURN_TO_MINE, mode, SOUTH, WEST_EDGE, agility);
			}
		}
	}

	@Test
	public void arrivingNearARouteStillTakesTheNearestOne()
	{
		// Below 73, Blood's Route to the mine walks the west road, 8 tiles from the edge.
		assertLeg(Leg.BLOOD_TO_MINE_SOUTH, RotationStep.MINE_FIRST, RcMode.BLOOD, SOUTH, WEST_EDGE, 1);
		assertLeg(Leg.BLOOD_TO_MINE_NORTH, RotationStep.MINE_FIRST, RcMode.SOUL, NORTH, WEST_EDGE, 72);
	}

	@Test
	public void headingForTheDarkAltarFromFarAwayStillTakesTheNearestRoute()
	{
		// No Leg to the Dark Altar starts there. Both are 67 tiles off, so the first in Leg order.
		assertLeg(Leg.MINE_SOUTH_TO_DARK, RotationStep.GO_DARK_FIRST, RcMode.BLOOD, SOUTH, WEST_EDGE, 99);
	}

	@Test
	public void aStepWithNoDestinationPicksNothing()
	{
		assertNull(new RouteSelector(CATALOGUE).select(RotationStep.IDLE, RcMode.BLOOD, SOUTH, ZeahRcArea.DARK_ALTAR, 99));
	}

	@Test
	public void anEmptyCataloguePicksTheDestinationWithNoRoute()
	{
		RouteCatalogue empty = new RouteCatalogue(new Gson());
		empty.load(null);

		RouteSelector.Selection selection = new RouteSelector(empty).select(
			RotationStep.GO_ALTAR, RcMode.SOUL, SOUTH, ZeahRcArea.DARK_ALTAR, 99);

		assertEquals(ZeahRcArea.SOUL_ALTAR, selection.getDestination());
		assertNull(selection.getLeg());
		assertTrue(selection.getRoute().isEmpty());
	}

	private static void assertLeg(Leg expected, RotationStep step, RcMode mode, WorldPoint runestone,
		WorldPoint player, int agility)
	{
		RouteSelector.Selection selection = new RouteSelector(CATALOGUE).select(step, mode, runestone, player, agility);
		assertEquals(step + " " + mode + " from " + player + " at " + agility, expected, selection.getLeg());
		assertEquals(CATALOGUE.route(expected, agility), selection.getRoute());
	}

	private static RouteCatalogue loadedCatalogue()
	{
		RouteCatalogue catalogue = new RouteCatalogue(new Gson());
		catalogue.load();
		return catalogue;
	}
}
