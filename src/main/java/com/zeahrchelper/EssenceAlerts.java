package com.zeahrchelper;

import javax.inject.Singleton;
import lombok.Builder;
import lombok.Value;

/**
 * Decides, one game tick at a time, when to alert the player about their blood essence while they
 * craft Blood runes in the Arceuus rune-crafting area. Pure: the plugin builds each
 * {@link Observation} and delivers the alert.
 * <p>
 * The "no active essence" alert goes out once when the problem starts, may repeat while it lasts,
 * and re-arms when an essence is activated or the player stops crafting Blood runes in the area.
 * <p>
 * The low-charges alert goes out once when the active essence's known charges go from above the
 * threshold to at or below it, never repeats, and re-arms when the count is known to be above the
 * threshold again. The first known count after none only sets the baseline.
 */
@Singleton
public class EssenceAlerts
{
	static final String NEED_ESSENCE = "Zeah RC: You need a blood essence";
	static final String ACTIVATE_ESSENCE = "Zeah RC: Activate your blood essence";
	private static final String LOW_CHARGES = "Zeah RC: Blood essence low (%d charges)";

	@Value
	@Builder
	public static class Observation
	{
		boolean inArea;
		/** The resolved mode is Blood (Auto already resolved). */
		boolean bloodMode;
		boolean hasActiveEssence;
		boolean hasInactiveEssence;
		/** The active essence's charges, or null when unknown. */
		Integer charges;
		long nowMillis;
		/** Warn when the active essence is at or below this many charges; 0 turns that off. */
		int lowChargesThreshold;
		/** Repeat the "no active essence" alert this often while it lasts; 0 never repeats. */
		long repeatIntervalMillis;
	}

	@Value
	public static class Outcome
	{
		/** The alert to send this tick, or null. */
		String alert;
		/** Watching, and no essence is active: for the status panel and inventory outline. */
		boolean noActiveEssence;
	}

	/** The "no active essence" alert has gone out for the current problem. */
	private boolean noActiveAlerted;
	private long lastNoActiveAlertMillis;
	/** The active essence's charges on the last watched tick, or null when unknown or none was active. */
	private Integer lastCharges;
	/** The latest outcome's no-active flag. */
	private boolean noActiveEssence;

	/** Forget alert state, e.g. on the login screen, on hop or when the plugin stops. */
	public void reset()
	{
		noActiveAlerted = false;
		lastCharges = null;
		noActiveEssence = false;
	}

	/** Watching, and no essence was active, as of the latest observation: for the overlays. */
	public boolean isNoActiveEssence()
	{
		return noActiveEssence;
	}

	public Outcome observe(Observation observation)
	{
		Outcome outcome = decide(observation);
		noActiveEssence = outcome.isNoActiveEssence();
		return outcome;
	}

	private Outcome decide(Observation observation)
	{
		if (!observation.isInArea() || !observation.isBloodMode())
		{
			reset();
			return new Outcome(null, false);
		}

		if (observation.isHasActiveEssence())
		{
			noActiveAlerted = false;
			return new Outcome(lowChargesAlert(observation), false);
		}

		lastCharges = null;
		long now = observation.getNowMillis();
		long repeat = observation.getRepeatIntervalMillis();
		boolean due = !noActiveAlerted || (repeat > 0 && now - lastNoActiveAlertMillis >= repeat);
		String alert = null;
		if (due)
		{
			noActiveAlerted = true;
			lastNoActiveAlertMillis = now;
			alert = observation.isHasInactiveEssence() ? ACTIVATE_ESSENCE : NEED_ESSENCE;
		}
		return new Outcome(alert, true);
	}

	private String lowChargesAlert(Observation observation)
	{
		Integer charges = observation.getCharges();
		int threshold = observation.getLowChargesThreshold();
		boolean crossed = threshold > 0 && lastCharges != null && charges != null
			&& lastCharges > threshold && charges <= threshold;
		lastCharges = charges;
		return crossed ? String.format(LOW_CHARGES, charges) : null;
	}
}
