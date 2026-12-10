package com.zeahrchelper;

import lombok.Getter;
import lombok.Setter;

/**
 * How far the current Trip has got. Kept through a relog on the same account, so relogging beside
 * the Dark Altar to restore One-click doesn't make the Second Load look like the First.
 */
@Getter
@Setter
final class TripProgress
{
	/** No account seen yet; {@code Client#getAccountHash} uses the same value for an unknown one. */
	private static final long NO_ACCOUNT = -1L;

	private RotationStep lastStep = RotationStep.IDLE;
	/** True once the Second Load has actually been mined this Trip - there is no Third Load. */
	private boolean secondLoadReached;
	@Getter(lombok.AccessLevel.NONE)
	@Setter(lombok.AccessLevel.NONE)
	private long account = NO_ACCOUNT;

	void reset()
	{
		clearTrip();
		account = NO_ACCOUNT;
	}

	/** A login: keep the Trip if it's the account it belongs to, otherwise start afresh. */
	void loggedIn(long accountHash)
	{
		if (account != NO_ACCOUNT && accountHash != account)
		{
			clearTrip();
		}
		account = accountHash;
	}

	private void clearTrip()
	{
		lastStep = RotationStep.IDLE;
		secondLoadReached = false;
	}
}
