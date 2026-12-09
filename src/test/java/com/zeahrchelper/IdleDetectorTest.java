package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class IdleDetectorTest
{
	private static final int SLOTS = 28;

	private final IdleDetector detector = new IdleDetector();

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

	private static IdleDetector.Observation.ObservationBuilder tick(
		InventorySnapshot previous, InventorySnapshot current)
	{
		return IdleDetector.Observation.builder()
			.previous(previous)
			.current(current)
			.inArea(true);
	}

	/** Only Dense Blocks besides the tools; the rest of the 28 slots are empty. */
	private static InventorySnapshot dense(int count)
	{
		return new InventorySnapshot(
			count, 0, 0, SLOTS - count, true, true, false, false, true, false, -1, true, false, 0, 0, false);
	}
}
