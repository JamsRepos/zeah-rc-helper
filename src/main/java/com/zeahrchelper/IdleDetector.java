package com.zeahrchelper;

import lombok.Builder;
import lombok.Value;

/**
 * Decides, one game tick at a time, when the player has become Idle (see GLOSSARY.md) and when
 * to alert them. Pure: the plugin builds each {@link Observation} and delivers the alert.
 * <p>
 * One alert goes out per Idle episode. The episode ends, and the alert re-arms, when the player
 * moves or starts animating.
 */
public class IdleDetector
{
	@Value
	@Builder
	public static class Observation
	{
		InventorySnapshot previous;
		InventorySnapshot current;
		boolean moved;
		boolean animating;
		boolean inArea;
		String stepLabel;
	}

	@Value
	public static class Outcome
	{
		String alert;
		boolean idle;
	}

	/** The player is waiting on their own next click. */
	private boolean idle;
	/** The alert for the current Idle episode has gone out. */
	private boolean alerted;
	private boolean wasAnimating;

	/** Forget the current Idle episode, e.g. on the login screen or when the plugin stops. */
	public void reset()
	{
		idle = false;
		alerted = false;
		wasAnimating = false;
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

		if (isLoadFull(observation))
		{
			idle = true;
		}
		else if (observation.isMoved() || startedAnimating)
		{
			idle = false;
			alerted = false;
		}

		String alert = null;
		if (idle && !alerted)
		{
			alerted = true;
			String label = observation.getStepLabel();
			alert = "Zeah RC: " + (label == null ? "You're idle" : label);
		}
		return new Outcome(alert, idle);
	}

	/** Empty slots reach 0 while Dense Blocks go up. */
	private static boolean isLoadFull(Observation observation)
	{
		InventorySnapshot previous = observation.getPrevious();
		InventorySnapshot current = observation.getCurrent();
		return previous != null && current != null
			&& current.getEmptySlots() == 0
			&& current.getDenseBlocks() > previous.getDenseBlocks();
	}
}
