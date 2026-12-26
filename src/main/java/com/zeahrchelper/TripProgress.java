package com.zeahrchelper;

import javax.annotation.Nullable;
import javax.inject.Inject;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;

/**
 * How far the current Trip has got. Kept through a relog on the same account, so a relog mid-Trip
 * doesn't make the Second Load look like the First.
 * <p>
 * Whether the Second Load has been reached is also saved per account, so Resume still points to
 * the altar after a client restart or the plugin being turned off and on (issue #40).
 */
@Slf4j
final class TripProgress
{
	/** Where the Second-Load-reached flag is saved: the account's RS-profile config in production. */
	interface Store
	{
		/** The saved value, or null when nothing is saved or it can't be read. */
		@Nullable
		Boolean read();

		void write(boolean value);
	}

	/** No account seen yet; {@code Client#getAccountHash} uses the same value for an unknown one. */
	private static final long NO_ACCOUNT = -1L;

	private final Store store;

	@Getter
	private RotationStep lastStep = RotationStep.IDLE;
	/** True once the Second Load has actually been mined this Trip - there is no Third Load. */
	@Getter
	private boolean secondLoadReached;
	/** True from One-click being found lost at the Dark Altar until a relog at the Blood Altar or a new First Load. */
	@Getter
	private boolean oneClickLost;
	/** True from a logout or world hop until the first tile seen after it. */
	private boolean loginTilePending;
	private long account = NO_ACCOUNT;

	@Inject
	TripProgress(Store store)
	{
		this.store = store;
	}

	/** Drop the in-memory Trip; the saved flag stays for the next {@link #load()}. */
	void forget()
	{
		clearTrip();
		account = NO_ACCOUNT;
	}

	/**
	 * A login: keep the Trip if it's the account it belongs to, otherwise start afresh from what
	 * that account saved.
	 */
	void loggedIn(long accountHash)
	{
		if (account == NO_ACCOUNT || accountHash != account)
		{
			clearTrip();
			load();
		}
		account = accountHash;
	}

	/** A logout or world hop: the next tile seen is the one the player logs back in on. */
	void loggingOut()
	{
		loginTilePending = true;
	}

	/**
	 * This tick's tile. Logging back in at the Blood Altar keeps One-click on later Trips; one at
	 * the Dark Altar restores it for a single Trip, so it doesn't count (see ADR-0003).
	 */
	void noteTile(@Nullable WorldPoint tile)
	{
		if (tile == null || !loginTilePending)
		{
			return;
		}
		loginTilePending = false;
		if (ZeahRcArea.isAtBloodAltar(tile))
		{
			setOneClickLost(false, "relogged at the Blood Altar");
		}
	}

	/** One-click was found lost at the Dark Altar. */
	void noteOneClickLost()
	{
		setOneClickLost(true, "Blood Altar not loaded at the Dark Altar");
	}

	/**
	 * The active RS profile changed, possibly after {@link #loggedIn} read the previous one. Every
	 * change is written through, so the profile is authoritative: if it agrees with memory the Trip
	 * is kept (a same-account relog or hop), otherwise the Trip belongs elsewhere and starts afresh
	 * from what this profile saved.
	 */
	void profileChanged()
	{
		boolean saved = Boolean.TRUE.equals(store.read());
		if (saved != secondLoadReached)
		{
			clearTrip();
			secondLoadReached = saved;
		}
		log.debug("secondLoadReached reloaded for RS profile change: {}", secondLoadReached);
	}

	/** Read the saved flag into memory; nothing saved reads as false. */
	void load()
	{
		secondLoadReached = Boolean.TRUE.equals(store.read());
		log.debug("secondLoadReached loaded: {}", secondLoadReached);
	}

	/** Clear what the inventory shows is over: the Trip has ended, or a new First Load has started. */
	void crossCheck(InventorySnapshot inventory)
	{
		// An inventory that hasn't arrived yet scans as empty, which would look like the Trip ended.
		if (!inventory.isInventoryLoaded())
		{
			return;
		}
		if (RotationLogic.isNewFirstLoad(inventory))
		{
			setOneClickLost(false, "new First Load");
		}
		if (secondLoadReached && !RotationLogic.keepsSecondLoadReached(inventory))
		{
			setSecondLoadReached(false, "inventory cross-check");
		}
	}

	/** This tick's step: sets or clears the flag on the Trip's milestones, then becomes the last step. */
	void noteStep(RotationStep step)
	{
		if (RotationLogic.isTripCompleteTransition(lastStep, step))
		{
			setSecondLoadReached(false, "Trip complete");
		}
		if (RotationLogic.marksSecondLoadReached(step))
		{
			setSecondLoadReached(true, "Second Load venerated");
		}
		lastStep = step;
	}

	/** Writes through to the store only when the value changes, never every tick. */
	private void setSecondLoadReached(boolean value, String reason)
	{
		if (value == secondLoadReached)
		{
			return;
		}
		secondLoadReached = value;
		store.write(value);
		log.debug("secondLoadReached → {} ({})", value, reason);
	}

	private void setOneClickLost(boolean value, String reason)
	{
		if (value == oneClickLost)
		{
			return;
		}
		oneClickLost = value;
		log.debug("oneClickLost → {} ({})", value, reason);
	}

	private void clearTrip()
	{
		lastStep = RotationStep.IDLE;
		secondLoadReached = false;
		oneClickLost = false;
	}
}
