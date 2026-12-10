package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class EssenceAlertsTest
{
	private static final long GAME_TICK_MILLIS = 600;

	private final EssenceAlerts alerts = new EssenceAlerts();
	/** Game time; each {@link #tick} moves it on by one game tick. */
	private long now;

	@Test
	public void enteringInBloodModeWithNoEssenceAlertsOnce()
	{
		EssenceAlerts.Outcome entered = alerts.observe(none().build());
		EssenceAlerts.Outcome next = alerts.observe(none().build());

		assertEquals(EssenceAlerts.NEED_ESSENCE, entered.getAlert());
		assertTrue(entered.isNoActiveEssence());
		assertNull(next.getAlert());
		assertTrue(next.isNoActiveEssence());
	}

	@Test
	public void enteringWithOnlyAnInactiveEssenceAsksToActivateIt()
	{
		EssenceAlerts.Outcome entered = alerts.observe(inactive().build());

		assertEquals(EssenceAlerts.ACTIVATE_ESSENCE, entered.getAlert());
		assertTrue(entered.isNoActiveEssence());
	}

	@Test
	public void enteringWithAnActiveEssenceDoesNotAlert()
	{
		EssenceAlerts.Outcome entered = alerts.observe(active().build());

		assertNull(entered.getAlert());
		assertFalse(entered.isNoActiveEssence());
	}

	@Test
	public void theFirstObservationAfterAResetCountsAsEntering()
	{
		alerts.observe(none().build());
		alerts.reset();

		assertEquals(EssenceAlerts.NEED_ESSENCE, alerts.observe(none().build()).getAlert());
	}

	@Test
	public void switchingFromSoulToBloodInsideTheAreaAlerts()
	{
		EssenceAlerts.Outcome soul = alerts.observe(none().bloodMode(false).build());
		EssenceAlerts.Outcome blood = alerts.observe(none().build());

		assertNull(soul.getAlert());
		assertFalse(soul.isNoActiveEssence());
		assertEquals(EssenceAlerts.NEED_ESSENCE, blood.getAlert());
	}

	@Test
	public void soulModeNeverAlerts()
	{
		for (int i = 0; i < 100; i++)
		{
			EssenceAlerts.Outcome outcome = alerts.observe(none().bloodMode(false).repeatIntervalMillis(5_000).build());

			assertNull(outcome.getAlert());
			assertFalse(outcome.isNoActiveEssence());
		}
	}

	@Test
	public void outsideTheAreaNothingIsWrong()
	{
		for (int i = 0; i < 100; i++)
		{
			EssenceAlerts.Outcome outcome = alerts.observe(none().inArea(false).repeatIntervalMillis(5_000).build());

			assertNull(outcome.getAlert());
			assertFalse(outcome.isNoActiveEssence());
		}
	}

	@Test
	public void anActiveEssenceDisappearingAlertsAgainAfterActivationClearedTheFirstAlert()
	{
		EssenceAlerts.Outcome entered = alerts.observe(inactive().build());
		EssenceAlerts.Outcome activated = alerts.observe(active().build());
		EssenceAlerts.Outcome crafting = alerts.observe(active().build());
		EssenceAlerts.Outcome crumbled = alerts.observe(none().build());

		assertEquals(EssenceAlerts.ACTIVATE_ESSENCE, entered.getAlert());
		assertNull(activated.getAlert());
		assertFalse(activated.isNoActiveEssence());
		assertNull(crafting.getAlert());
		assertEquals(EssenceAlerts.NEED_ESSENCE, crumbled.getAlert());
		assertTrue(crumbled.isNoActiveEssence());
	}

	@Test
	public void activatingStopsRepeats()
	{
		alerts.observe(inactive().repeatIntervalMillis(5_000).build());
		alerts.observe(active().repeatIntervalMillis(5_000).build());

		for (int i = 0; i < 50; i++)
		{
			assertNull(alerts.observe(active().repeatIntervalMillis(5_000).build()).getAlert());
		}
	}

	@Test
	public void leavingAndReEnteringAlertsAgain()
	{
		EssenceAlerts.Outcome first = alerts.observe(none().build());
		alerts.observe(none().inArea(false).build());
		EssenceAlerts.Outcome back = alerts.observe(none().build());

		assertEquals(EssenceAlerts.NEED_ESSENCE, first.getAlert());
		assertEquals(EssenceAlerts.NEED_ESSENCE, back.getAlert());
	}

	@Test
	public void aRepeatIntervalOfZeroNeverRepeats()
	{
		alerts.observe(none().build());

		for (int i = 0; i < 100; i++)
		{
			assertNull(alerts.observe(none().repeatIntervalMillis(0).build()).getAlert());
		}
	}

	@Test
	public void aRepeatIntervalRepeatsWhileNoEssenceIsActive()
	{
		// A 5 s interval is due on the first tick at or past 5 s: every 9 ticks (5.4 s).
		List<Integer> alertTicks = new ArrayList<>();
		for (int i = 0; i <= 25; i++)
		{
			if (alerts.observe(none().repeatIntervalMillis(5_000).build()).getAlert() != null)
			{
				alertTicks.add(i);
			}
		}

		assertEquals(Arrays.asList(0, 9, 18), alertTicks);
	}

	@Test
	public void aRepeatPicksTheMessageForTheCurrentInventory()
	{
		EssenceAlerts.Outcome first = alerts.observe(none().repeatIntervalMillis(5_000).build());
		EssenceAlerts.Outcome repeat = null;
		for (int i = 1; i <= 9; i++)
		{
			repeat = alerts.observe(inactive().repeatIntervalMillis(5_000).build());
		}

		assertEquals(EssenceAlerts.NEED_ESSENCE, first.getAlert());
		assertEquals(EssenceAlerts.ACTIVATE_ESSENCE, repeat.getAlert());
	}

	private EssenceAlerts.Observation.ObservationBuilder none()
	{
		return tick().hasActiveEssence(false).hasInactiveEssence(false);
	}

	private EssenceAlerts.Observation.ObservationBuilder inactive()
	{
		return tick().hasActiveEssence(false).hasInactiveEssence(true);
	}

	private EssenceAlerts.Observation.ObservationBuilder active()
	{
		return tick().hasActiveEssence(true).charges(1000);
	}

	/** One game tick inside the area in Blood mode, with the default settings. */
	private EssenceAlerts.Observation.ObservationBuilder tick()
	{
		long millis = now;
		now += GAME_TICK_MILLIS;
		return EssenceAlerts.Observation.builder()
			.inArea(true)
			.bloodMode(true)
			.nowMillis(millis)
			.lowChargesThreshold(100)
			.repeatIntervalMillis(0);
	}
}
