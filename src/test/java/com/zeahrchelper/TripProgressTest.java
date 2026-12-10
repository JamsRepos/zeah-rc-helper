package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class TripProgressTest
{
	private static final long ACCOUNT = 1234L;
	private static final long OTHER_ACCOUNT = 5678L;

	@Test
	public void relogOnTheSameAccountKeepsTheTrip()
	{
		// Relogging at the Dark Altar to restore One-click must not turn the Second Load back into the First.
		TripProgress trip = secondLoadOn(ACCOUNT);

		trip.loggedIn(ACCOUNT);

		assertTrue(trip.isSecondLoadReached());
		assertEquals(RotationStep.GO_ALTAR, trip.getLastStep());
	}

	@Test
	public void loggingInOnAnotherAccountStartsAFreshTrip()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);

		trip.loggedIn(OTHER_ACCOUNT);

		assertFalse(trip.isSecondLoadReached());
		assertEquals(RotationStep.IDLE, trip.getLastStep());
	}

	@Test
	public void resetClearsTheTrip()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);

		trip.reset();

		assertFalse(trip.isSecondLoadReached());
		assertEquals(RotationStep.IDLE, trip.getLastStep());
	}

	private static TripProgress secondLoadOn(long account)
	{
		TripProgress trip = new TripProgress();
		trip.loggedIn(account);
		trip.setLastStep(RotationStep.GO_ALTAR);
		trip.setSecondLoadReached(true);
		return trip;
	}
}
