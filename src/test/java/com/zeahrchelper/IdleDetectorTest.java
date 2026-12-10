package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class IdleDetectorTest
{
	private static final int SLOTS = 28;
	private static final long GAME_TICK_MILLIS = 600;
	private static final long GRACE_DELAY_MILLIS = 5_000;

	private final IdleDetector detector = new IdleDetector();
	/** Game time; each {@link #tick} moves it on by one game tick. */
	private long now;

	@Test
	public void standingStillAlertsOnceTheGraceDelayHasPassed()
	{
		IdleDetector.Outcome arrived = detector.observe(tick(dense(0), dense(0)).moved(true).stepLabel("Venerate").build());
		IdleDetector.Outcome beforeDelay = null;
		// 8 still ticks = 4.8 s, just short of the 5 s grace delay.
		for (int i = 0; i < 8; i++)
		{
			beforeDelay = detector.observe(tick(dense(0), dense(0)).stepLabel("Venerate").build());
			assertNull(beforeDelay.getAlert());
		}
		IdleDetector.Outcome afterDelay = detector.observe(tick(dense(0), dense(0)).stepLabel("Venerate").build());

		assertFalse(arrived.isIdle());
		assertFalse(beforeDelay.isIdle());
		assertEquals("Zeah RC: Venerate", afterDelay.getAlert());
		assertTrue(afterDelay.isIdle());
	}

	@Test
	public void recentInputHoldsTheAlertUntilInputHasBeenQuietForTheGraceDelay()
	{
		IdleDetector.Outcome loadFull = detector.observe(
			tick(dense(SLOTS - 1), dense(SLOTS)).millisSinceInput(1_000).stepLabel("Venerate").build());
		IdleDetector.Outcome stillRecent = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).millisSinceInput(4_900).stepLabel("Venerate").build());
		IdleDetector.Outcome quiet = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).millisSinceInput(5_000).stepLabel("Venerate").build());
		IdleDetector.Outcome after = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).millisSinceInput(5_600).stepLabel("Venerate").build());

		assertNull(loadFull.getAlert());
		assertTrue(loadFull.isIdle());
		assertNull(stillRecent.getAlert());
		assertEquals("Zeah RC: Venerate", quiet.getAlert());
		assertNull(after.getAlert());
	}

	@Test
	public void aHeldAlertIsDroppedIfThePlayerActsFirst()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).millisSinceInput(0).stepLabel("Venerate").build());

		IdleDetector.Outcome walking = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).moved(true).stepLabel("Venerate").build());
		IdleDetector.Outcome stopped = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).stepLabel("Venerate").build());

		assertNull(walking.getAlert());
		assertNull(stopped.getAlert());
	}

	@Test
	public void aRepeatIntervalOfZeroNeverRepeats()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());

		for (int i = 0; i < 100; i++)
		{
			assertNull(detector.observe(
				tick(dense(SLOTS), dense(SLOTS)).repeatIntervalMillis(0).stepLabel("Venerate").build()).getAlert());
		}
	}

	@Test
	public void aRepeatIntervalRepeatsWhileIdleAndStopsWhenTheEpisodeEnds()
	{
		// A 5 s interval is due on the first tick at or past 5 s: every 9 ticks (5.4 s).
		List<Integer> alertTicks = new ArrayList<>();
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).repeatIntervalMillis(5_000).stepLabel("Venerate").build());
		alertTicks.add(0);
		for (int i = 1; i <= 25; i++)
		{
			if (detector.observe(tick(dense(SLOTS), dense(SLOTS))
				.repeatIntervalMillis(5_000).stepLabel("Venerate").build()).getAlert() != null)
			{
				alertTicks.add(i);
			}
		}
		IdleDetector.Outcome walking = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).moved(true).repeatIntervalMillis(5_000).stepLabel("Venerate").build());
		IdleDetector.Outcome stopped = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).repeatIntervalMillis(5_000).stepLabel("Venerate").build());

		assertEquals(Arrays.asList(0, 9, 18), alertTicks);
		assertNull(walking.getAlert());
		assertNull(stopped.getAlert());
	}

	@Test
	public void anExactSignalThenTheFallbackAlertsOnlyOnce()
	{
		IdleDetector.Outcome loadFull = detector.observe(
			tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());
		int alerts = 0;
		for (int i = 0; i < 20; i++)
		{
			if (detector.observe(tick(dense(SLOTS), dense(SLOTS)).stepLabel("Venerate").build()).getAlert() != null)
			{
				alerts++;
			}
		}

		assertEquals("Zeah RC: Venerate", loadFull.getAlert());
		assertEquals(0, alerts);
	}

	@Test
	public void animatingWhileStandingStillNeverTriggersTheFallback()
	{
		for (int i = 0; i < 50; i++)
		{
			IdleDetector.Outcome outcome = detector.observe(
				tick(carrying(0, 10, 1), carrying(0, 10, 1)).animating(true).stepLabel("Chisel").build());

			assertNull(outcome.getAlert());
			assertFalse(outcome.isIdle());
		}
	}

	@Test
	public void loadFillingAlertsStraightAwayWithTheStepLabel()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(dense(SLOTS - 1), dense(SLOTS))
			.animating(true)
			.stepLabel("Venerate")
			.build());

		assertEquals("Zeah RC: Venerate", outcome.getAlert());
		assertTrue(outcome.isIdle());
	}

	@Test
	public void miningInPlaceNeverAlerts()
	{
		for (int count = 0; count < SLOTS; count++)
		{
			IdleDetector.Outcome outcome = detector.observe(tick(dense(count), dense(count + 1))
				.animating(true)
				.stepLabel("Mine")
				.build());
			if (count + 1 < SLOTS)
			{
				assertNull(outcome.getAlert());
				assertFalse(outcome.isIdle());
			}
		}
	}

	@Test
	public void staysQuietForTheRestOfTheIdleEpisode()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).animating(true).stepLabel("Venerate").build());

		IdleDetector.Outcome lingering = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).animating(true).stepLabel("Venerate").build());
		IdleDetector.Outcome standing = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).stepLabel("Venerate").build());

		assertNull(lingering.getAlert());
		assertTrue(lingering.isIdle());
		assertNull(standing.getAlert());
		assertTrue(standing.isIdle());
	}

	@Test
	public void movingReArmsTheAlertForTheNextLoad()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());

		IdleDetector.Outcome walking = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).moved(true).stepLabel("Venerate").build());
		detector.observe(tick(dense(SLOTS), dense(0)).stepLabel("Chisel").build());
		IdleDetector.Outcome nextLoad = detector.observe(
			tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());

		assertFalse(walking.isIdle());
		assertNull(walking.getAlert());
		assertEquals("Zeah RC: Venerate", nextLoad.getAlert());
	}

	@Test
	public void startingToAnimateReArmsTheAlertForTheNextLoad()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());
		detector.observe(tick(dense(SLOTS), dense(SLOTS)).stepLabel("Venerate").build());

		IdleDetector.Outcome busy = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).animating(true).stepLabel("Venerate").build());
		IdleDetector.Outcome nextLoad = detector.observe(
			tick(dense(SLOTS - 1), dense(SLOTS)).animating(true).stepLabel("Venerate").build());

		assertFalse(busy.isIdle());
		assertEquals("Zeah RC: Venerate", nextLoad.getAlert());
	}

	@Test
	public void outsideTheAreaNeverAlertsAndIsNotIdle()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(dense(SLOTS - 1), dense(SLOTS))
			.inArea(false)
			.stepLabel("Venerate")
			.build());

		assertNull(outcome.getAlert());
		assertFalse(outcome.isIdle());
	}

	@Test
	public void leavingTheAreaEndsTheIdleEpisode()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());

		IdleDetector.Outcome outside = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).inArea(false).stepLabel("Venerate").build());
		IdleDetector.Outcome back = detector.observe(
			tick(dense(SLOTS), dense(SLOTS)).stepLabel("Venerate").build());

		assertFalse(outside.isIdle());
		assertFalse(back.isIdle());
		assertNull(back.getAlert());
	}

	@Test
	public void resetStartsAFreshEpisode()
	{
		detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());

		detector.reset();
		IdleDetector.Outcome afterReset = detector.observe(
			tick(dense(SLOTS - 1), dense(SLOTS)).stepLabel("Venerate").build());

		assertEquals("Zeah RC: Venerate", afterReset.getAlert());
	}

	@Test
	public void withNoStepLabelTheAlertSaysYoureIdle()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(dense(SLOTS - 1), dense(SLOTS)).build());

		assertEquals("Zeah RC: You're idle", outcome.getAlert());
	}

	@Test
	public void venerateDoneAlertsStraightAway()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(carrying(SLOTS, 0, 0), carrying(0, SLOTS, 0))
			.animating(true)
			.stepLabel("Chisel")
			.build());

		assertEquals("Zeah RC: Chisel", outcome.getAlert());
		assertTrue(outcome.isIdle());
	}

	@Test
	public void lastDarkBlockChiselledAlertsStraightAway()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(carrying(0, 1, 36), carrying(0, 0, 40))
			.animating(true)
			.moved(true)
			.stepLabel("Return")
			.build());

		assertEquals("Zeah RC: Return", outcome.getAlert());
	}

	@Test
	public void chisellingInPlaceNeverAlerts()
	{
		for (int dark = SLOTS - 1; dark > 1; dark--)
		{
			IdleDetector.Outcome outcome = detector.observe(
				tick(carrying(0, dark, 1), carrying(0, dark - 1, 1)).animating(true).stepLabel("Chisel").build());

			assertNull(outcome.getAlert());
			assertFalse(outcome.isIdle());
		}
	}

	@Test
	public void darkBlocksStayingAtZeroDoNotAlert()
	{
		IdleDetector.Outcome outcome = detector.observe(
			tick(carrying(5, 0, 0), carrying(6, 0, 0)).animating(true).stepLabel("Mine").build());

		assertNull(outcome.getAlert());
	}

	@Test
	public void bindingTheFragmentsAlertsStraightAway()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(carrying(0, 20, 120), carrying(0, 20, 0))
			.animating(true)
			.stepLabel("Chisel")
			.build());

		assertEquals("Zeah RC: Chisel", outcome.getAlert());
	}

	@Test
	public void runestoneDepletingAlertsStraightAway()
	{
		IdleDetector.Outcome outcome = detector.observe(tick(dense(10), dense(11))
			.runestoneDepleted(true)
			.animating(true)
			.stepLabel("Mine")
			.build());

		assertEquals("Zeah RC: Mine", outcome.getAlert());
		assertTrue(outcome.isIdle());
	}

	/** The next game tick, in the area, with the default grace delay and no recent input. */
	private IdleDetector.Observation.ObservationBuilder tick(
		InventorySnapshot previous, InventorySnapshot current)
	{
		now += GAME_TICK_MILLIS;
		return IdleDetector.Observation.builder()
			.previous(previous)
			.current(current)
			.inArea(true)
			.nowMillis(now)
			.graceDelayMillis(GRACE_DELAY_MILLIS)
			.millisSinceInput(60_000);
	}

	/** Only Dense Blocks besides the tools; the rest of the 28 slots are empty. */
	private static InventorySnapshot dense(int count)
	{
		return carrying(count, 0, 0);
	}

	/** The fragment stack takes one slot; every other slot not holding a block is empty. */
	private static InventorySnapshot carrying(int dense, int dark, int fragments)
	{
		int used = dense + dark + (fragments > 0 ? 1 : 0);
		return new InventorySnapshot(dense, dark, fragments, SLOTS - used,
			true, true, false, false, true, false, -1, true, fragments > 0, 0, 0, false, true);
	}
}
