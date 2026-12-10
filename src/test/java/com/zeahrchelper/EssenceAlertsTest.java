package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
	public void noActiveEssenceHoldsTheLatestOutcomeUntilAReset()
	{
		assertFalse(alerts.isNoActiveEssence());

		alerts.observe(none().build());
		assertTrue(alerts.isNoActiveEssence());

		alerts.observe(active().build());
		assertFalse(alerts.isNoActiveEssence());

		alerts.observe(inactive().build());
		alerts.reset();
		assertFalse(alerts.isNoActiveEssence());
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

	@Test
	public void crossingTheLowChargesThresholdAlertsOnceWithTheCount()
	{
		EssenceAlerts.Outcome above = alerts.observe(active().charges(101).build());
		EssenceAlerts.Outcome crossed = alerts.observe(active().charges(100).build());

		assertNull(above.getAlert());
		assertEquals("Zeah RC: Blood essence low (100 charges)", crossed.getAlert());
		assertFalse(crossed.isNoActiveEssence());
	}

	@Test
	public void aLowChargesThresholdOfZeroNeverAlerts()
	{
		for (int charges = 5; charges >= 0; charges--)
		{
			assertNull(alerts.observe(active().charges(charges).lowChargesThreshold(0).build()).getAlert());
		}
	}

	@Test
	public void aFreshActivationAlreadyBelowTheThresholdOnlySetsTheBaseline()
	{
		alerts.observe(active().charges(150).build());
		alerts.observe(none().build());

		assertNull(alerts.observe(active().charges(50).build()).getAlert());
	}

	@Test
	public void aFirstKnownCountAlreadyLowDoesNotAlert()
	{
		EssenceAlerts.Outcome loggedIn = alerts.observe(active().charges(40).build());
		EssenceAlerts.Outcome crafted = alerts.observe(active().charges(30).build());

		assertNull(loggedIn.getAlert());
		assertNull(crafted.getAlert());
	}

	@Test
	public void theCountDroppingFurtherDoesNotAlertAgain()
	{
		alerts.observe(active().charges(110).build());
		assertEquals("Zeah RC: Blood essence low (95 charges)", alerts.observe(active().charges(95).build()).getAlert());

		for (int charges = 80; charges > 0; charges -= 15)
		{
			assertNull(alerts.observe(active().charges(charges).build()).getAlert());
		}
	}

	@Test
	public void aFreshEssenceAboveTheThresholdReArmsTheLowChargesAlert()
	{
		alerts.observe(active().charges(105).build());
		EssenceAlerts.Outcome first = alerts.observe(active().charges(90).build());
		alerts.observe(active().charges(45).build());
		// It crumbles; the player activates a fresh one and crafts it down past the threshold.
		alerts.observe(inactive().build());
		List<String> freshAlerts = new ArrayList<>();
		for (int charges = 1000; charges >= 50; charges -= 50)
		{
			String alert = alerts.observe(active().charges(charges).build()).getAlert();
			if (alert != null)
			{
				freshAlerts.add(alert);
			}
		}

		assertEquals("Zeah RC: Blood essence low (90 charges)", first.getAlert());
		assertEquals(Collections.singletonList("Zeah RC: Blood essence low (100 charges)"), freshAlerts);
	}

	@Test
	public void theLowChargesAlertNeverRepeats()
	{
		alerts.observe(active().charges(120).repeatIntervalMillis(5_000).build());
		EssenceAlerts.Outcome crossed = alerts.observe(active().charges(99).repeatIntervalMillis(5_000).build());

		assertEquals("Zeah RC: Blood essence low (99 charges)", crossed.getAlert());
		for (int i = 0; i < 100; i++)
		{
			assertNull(alerts.observe(active().charges(99).repeatIntervalMillis(5_000).build()).getAlert());
		}
	}

	@Test
	public void unknownChargesNeverAlertLow()
	{
		EssenceAlerts.Outcome above = alerts.observe(active().charges(150).build());
		EssenceAlerts.Outcome unknown = alerts.observe(active().charges(null).build());
		EssenceAlerts.Outcome knownAgain = alerts.observe(active().charges(50).build());

		assertNull(above.getAlert());
		assertNull(unknown.getAlert());
		assertNull(knownAgain.getAlert());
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
