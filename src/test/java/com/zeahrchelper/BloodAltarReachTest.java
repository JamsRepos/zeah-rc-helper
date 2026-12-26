package com.zeahrchelper;

import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class BloodAltarReachTest
{
	private static final WorldPoint MINE_EDGE_IN = new WorldPoint(1765, 3855, 0);
	private static final WorldPoint MINE_EDGE_OUT = new WorldPoint(1766, 3855, 0);
	private static final WorldPoint SOUTH_OF_DARK_ALTAR = ZeahRcArea.DARK_APPROACH;
	private static final WorldPoint ONE_TILE_SHORT = new WorldPoint(1723, 3879, 0);
	private static final WorldPoint DARK_ALTAR = ZeahRcArea.DARK_ALTAR;
	private static final WorldPoint BLOOD_STAND = ZeahRcArea.BLOOD_ALTAR_STAND;

	@Test
	public void reachIsMeasuredToTheNearestFootprintTile()
	{
		assertEquals(46, BloodAltarReach.reachTo(MINE_EDGE_IN));
		assertEquals(46, BloodAltarReach.reachTo(SOUTH_OF_DARK_ALTAR));
		assertEquals(47, BloodAltarReach.reachTo(MINE_EDGE_OUT));
		assertEquals(47, BloodAltarReach.reachTo(ONE_TILE_SHORT));
		assertEquals(50, BloodAltarReach.reachTo(DARK_ALTAR));
		assertEquals(0, BloodAltarReach.reachTo(ZeahRcArea.BLOOD_ALTAR));
	}

	@Test
	public void goAltarReadyWhenInReachAndLoaded()
	{
		assertEquals(BloodAltarReach.State.READY, at(SOUTH_OF_DARK_ALTAR, true));
		assertEquals(BloodAltarReach.State.READY, at(MINE_EDGE_IN, true));
	}

	@Test
	public void goAltarStandThenClickWhenOutsideReach()
	{
		assertEquals(BloodAltarReach.State.STAND_THEN_CLICK, at(ONE_TILE_SHORT, true));
		assertEquals(BloodAltarReach.State.STAND_THEN_CLICK, at(DARK_ALTAR, true));
	}

	@Test
	public void goAltarReadyAfterAltarClickEvenOutsideReach()
	{
		assertEquals(BloodAltarReach.State.READY,
			BloodAltarReach.evaluate(RotationStep.GO_ALTAR, RcMode.BLOOD, DARK_ALTAR, true, true));
	}

	@Test
	public void goAltarWalkWhenAltarNotLoaded()
	{
		assertEquals(BloodAltarReach.State.WALK, at(SOUTH_OF_DARK_ALTAR, false));
	}

	@Test
	public void goAltarWalkWithinReachWhenAltarOnlyInExtendedBand()
	{
		// GPU extended map loading can spawn the altar outside the loaded scene: visible, not clickable.
		assertEquals(46, BloodAltarReach.reachTo(MINE_EDGE_IN));
		assertEquals(BloodAltarReach.State.WALK, at(MINE_EDGE_IN, false));
		assertEquals(BloodAltarReach.State.WALK, at(SOUTH_OF_DARK_ALTAR, false));
		assertEquals(BloodAltarReach.State.WALK,
			BloodAltarReach.evaluate(RotationStep.GO_ALTAR, RcMode.BLOOD, SOUTH_OF_DARK_ALTAR, false, true));
	}

	@Test
	public void otherStepsAndSoulsDoNotApply()
	{
		assertEquals(BloodAltarReach.State.NONE,
			BloodAltarReach.evaluate(RotationStep.GO_DARK_SECOND, RcMode.BLOOD, DARK_ALTAR, true));
		assertEquals(BloodAltarReach.State.NONE,
			BloodAltarReach.evaluate(RotationStep.GO_ALTAR, RcMode.SOUL, SOUTH_OF_DARK_ALTAR, true));
		assertEquals(BloodAltarReach.State.NONE,
			BloodAltarReach.evaluate(RotationStep.GO_ALTAR, RcMode.BLOOD, null, true));
	}

	@Test
	public void oneClickIsLostOnTheWayToTheAltarWithTheAltarUnloaded()
	{
		assertTrue(BloodAltarReach.isOneClickLost(RotationStep.GO_ALTAR, RcMode.BLOOD, DARK_ALTAR, false));
	}

	@Test
	public void oneClickIsNotLostWhileTheAltarIsLoaded()
	{
		assertFalse(BloodAltarReach.isOneClickLost(RotationStep.GO_ALTAR, RcMode.BLOOD, DARK_ALTAR, true));
	}

	@Test
	public void oneClickIsLostWhenArrivingToVenerateTheSecondLoad()
	{
		assertTrue(BloodAltarReach.isOneClickLost(RotationStep.GO_DARK_SECOND, RcMode.BLOOD, DARK_ALTAR, false));
	}

	@Test
	public void oneClickIsNotJudgedOnTheFirstLoad()
	{
		assertFalse(BloodAltarReach.isOneClickLost(RotationStep.GO_DARK_FIRST, RcMode.BLOOD, DARK_ALTAR, false));
	}

	@Test
	public void oneClickIsNotJudgedInSoulMode()
	{
		for (RotationStep step : RotationStep.values())
		{
			assertFalse(step.name(), BloodAltarReach.isOneClickLost(step, RcMode.SOUL, DARK_ALTAR, false));
		}
	}

	@Test
	public void oneClickIsJudgedWithinTwelveTilesOfTheDarkAltar()
	{
		WorldPoint edge = DARK_ALTAR.dy(-12);
		WorldPoint pastEdge = DARK_ALTAR.dy(-13);
		assertTrue(BloodAltarReach.isOneClickLost(RotationStep.GO_ALTAR, RcMode.BLOOD, edge, false));
		assertFalse(BloodAltarReach.isOneClickLost(RotationStep.GO_ALTAR, RcMode.BLOOD, pastEdge, false));
	}

	@Test
	public void oneClickIsNotJudgedWithoutAPlayerTile()
	{
		assertFalse(BloodAltarReach.isOneClickLost(RotationStep.GO_ALTAR, RcMode.BLOOD, null, false));
	}

	@Test
	public void relogHintShowsAtTheBloodAltarOnceCraftingIsDone()
	{
		assertTrue(relogHint(RotationStep.RETURN_TO_MINE, RcMode.BLOOD, BLOOD_STAND, true));
	}

	@Test
	public void relogHintHiddenWhenOneClickWasNotLost()
	{
		assertFalse(relogHint(RotationStep.RETURN_TO_MINE, RcMode.BLOOD, BLOOD_STAND, false));
	}

	@Test
	public void relogHintHiddenAtTheDarkAltar()
	{
		for (RotationStep step : RotationStep.values())
		{
			assertFalse(step.name(), relogHint(step, RcMode.BLOOD, SOUTH_OF_DARK_ALTAR, true));
		}
	}

	@Test
	public void relogHintWaitsForTheLastCraft()
	{
		assertFalse(relogHint(RotationStep.GO_ALTAR, RcMode.BLOOD, BLOOD_STAND, true));
		assertFalse(relogHint(RotationStep.CRAFT_FRAGMENTS, RcMode.BLOOD, BLOOD_STAND, true));
		assertFalse(relogHint(RotationStep.CHISEL_AT_ALTAR, RcMode.BLOOD, BLOOD_STAND, true));
		assertFalse(relogHint(RotationStep.CRAFT_REMAINING, RcMode.BLOOD, BLOOD_STAND, true));
	}

	@Test
	public void relogHintHiddenAfterWalkingAwayInSoulModeAndWithoutATile()
	{
		WorldPoint pastEdge = ZeahRcArea.BLOOD_ALTAR.dy(-13);
		assertFalse(relogHint(RotationStep.RETURN_TO_MINE, RcMode.BLOOD, pastEdge, true));
		assertFalse(relogHint(RotationStep.RETURN_TO_MINE, RcMode.SOUL, BLOOD_STAND, true));
		assertFalse(relogHint(RotationStep.RETURN_TO_MINE, RcMode.BLOOD, null, true));
	}

	private static boolean relogHint(RotationStep step, RcMode rune, WorldPoint tile, boolean oneClickLost)
	{
		return BloodAltarReach.showsRelogHint(step, rune, tile, oneClickLost);
	}

	private static BloodAltarReach.State at(WorldPoint tile, boolean altarInScene)
	{
		return BloodAltarReach.evaluate(RotationStep.GO_ALTAR, RcMode.BLOOD, tile, altarInScene);
	}
}
