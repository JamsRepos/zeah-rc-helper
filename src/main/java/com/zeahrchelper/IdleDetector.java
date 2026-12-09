package com.zeahrchelper;

import javax.inject.Singleton;
import lombok.Builder;
import lombok.Getter;
import lombok.Value;

/**
 * Decides, one game tick at a time, when the player has become Idle (see GLOSSARY.md) and when
 * to alert them. Pure: the plugin builds each {@link Observation} and delivers the alert.
 * <p>
 * One alert goes out per Idle episode. The episode ends, and the alert re-arms, when the player
 * moves or starts animating.
 */
@Singleton
public class IdleDetector
{
	@Value
	@Builder
	public static class Observation
	{
		InventorySnapshot previous;
		InventorySnapshot current;
		/** The runestone the player was mining went depleted since the last tick. */
		boolean runestoneDepleted;
		boolean moved;
		boolean animating;
		boolean inArea;
		String stepLabel;
		long nowMillis;
		/** How long standing still without animating counts as Idle when no exact signal fired. */
		long graceDelayMillis;
		/** Time since the player last used the mouse or keyboard. */
		long millisSinceInput;
		/** Repeat the alert this often while still Idle; 0 never repeats. */
		long repeatIntervalMillis;
	}

	@Value
	public static class Outcome
	{
		String alert;
		boolean idle;
	}

	/** The player is waiting on their own next click. */
	@Getter
	private boolean idle;
	/** The alert for the current Idle episode has gone out. */
	private boolean alerted;
	private long lastAlertMillis;
	private boolean wasAnimating;
	/** When the player last moved or animated; null until the first observation. */
	private Long lastActiveMillis;

	/** Forget the current Idle episode, e.g. on the login screen or when the plugin stops. */
	public void reset()
	{
		idle = false;
		alerted = false;
		wasAnimating = false;
		lastActiveMillis = null;
	}

	public Outcome observe(Observation observation)
	{
		if (!observation.isInArea())
		{
			reset();
			return new Outcome(null, false);
		}

		boolean startedAnimating = observation.isAnimating() && !wasAnimating;
		wasAnimating = observation.isAnimating();
		long now = observation.getNowMillis();
		if (lastActiveMillis == null || observation.isMoved() || observation.isAnimating())
		{
			lastActiveMillis = now;
		}

		if (stepFinished(observation))
		{
			idle = true;
		}
		else if (observation.isMoved() || startedAnimating)
		{
			idle = false;
			alerted = false;
		}
		else if (now - lastActiveMillis >= observation.getGraceDelayMillis())
		{
			// Fallback: no exact signal, but no movement or animation for the grace delay.
			idle = true;
		}

		String alert = null;
		// Recent input holds the alert back; it stays due until input has been quiet for the
		// grace delay, and is dropped if the player moves or starts animating first.
		boolean inputQuiet = observation.getMillisSinceInput() >= observation.getGraceDelayMillis();
		long repeat = observation.getRepeatIntervalMillis();
		boolean due = !alerted || (repeat > 0 && now - lastAlertMillis >= repeat);
		if (idle && due && inputQuiet)
		{
			alerted = true;
			lastAlertMillis = now;
			String label = observation.getStepLabel();
			alert = "Zeah RC: " + (label == null ? "You're idle" : label);
		}
		return new Outcome(alert, idle);
	}

	/** An exact signal that the current step has finished, so the player is Idle straight away. */
	private static boolean stepFinished(Observation observation)
	{
		if (observation.isRunestoneDepleted())
		{
			return true;
		}
		InventorySnapshot previous = observation.getPrevious();
		InventorySnapshot current = observation.getCurrent();
		if (previous == null || current == null)
		{
			return false;
		}
		boolean loadFull = current.getEmptySlots() == 0
			&& current.getDenseBlocks() > previous.getDenseBlocks();
		boolean venerateDone = current.getDenseBlocks() < previous.getDenseBlocks()
			&& current.getDarkBlocks() > previous.getDarkBlocks();
		// Covers both the Chisel run and chiselling at the altar.
		boolean chisellingDone = previous.getDarkBlocks() > 0 && current.getDarkBlocks() == 0;
		// Binding uses up the whole Fragment stack. The count itself is partly inferred and a Check
		// can correct it downward mid-chisel, so the stack going away is the reliable signal.
		boolean bindingDone = previous.isHasFragments() && !current.isHasFragments();
		return loadFull || venerateDone || chisellingDone || bindingDone;
	}
}
