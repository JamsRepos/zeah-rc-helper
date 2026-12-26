package com.zeahrchelper;

import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class TripProgressTest
{
	private static final long ACCOUNT = 1234L;
	private static final long OTHER_ACCOUNT = 5678L;
	private static final int SLOTS = 28;

	private final MemoryStore store = new MemoryStore();

	@Test
	public void relogOnTheSameAccountKeepsTheTrip()
	{
		// A relog at the Dark Altar must not turn the Second Load back into the First.
		TripProgress trip = secondLoadOn(ACCOUNT);

		trip.loggedIn(ACCOUNT);

		assertTrue(trip.isSecondLoadReached());
		assertEquals(RotationStep.GO_ALTAR, trip.getLastStep());
	}

	@Test
	public void loggingInOnAnotherAccountStartsAFreshTrip()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);
		int writesBefore = store.writes;
		// The RS profile now reads the other account, which has nothing saved.
		store.saved = null;

		trip.loggedIn(OTHER_ACCOUNT);

		assertFalse(trip.isSecondLoadReached());
		assertEquals(RotationStep.IDLE, trip.getLastStep());
		assertEquals(writesBefore, store.writes);
	}

	@Test
	public void loadWithNothingSavedReadsFalse()
	{
		TripProgress trip = new TripProgress(store);

		trip.load();

		assertFalse(trip.isSecondLoadReached());
	}

	@Test
	public void loadRestoresASavedSecondLoad()
	{
		store.saved = true;
		TripProgress trip = new TripProgress(store);

		trip.load();

		assertTrue(trip.isSecondLoadReached());
	}

	@Test
	public void loggingInAfterARestartRestoresTheSavedSecondLoad()
	{
		store.saved = true;
		TripProgress trip = new TripProgress(store);

		trip.loggedIn(ACCOUNT);

		assertTrue(trip.isSecondLoadReached());
		assertEquals(RotationStep.IDLE, trip.getLastStep());
	}

	@Test
	public void forgetKeepsTheSavedValueForTheNextLoad()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);

		trip.forget();

		assertFalse(trip.isSecondLoadReached());
		assertEquals(RotationStep.IDLE, trip.getLastStep());
		assertEquals(Boolean.TRUE, store.saved);

		trip.load();

		assertTrue(trip.isSecondLoadReached());
	}

	@Test
	public void venerateTheSecondLoadSavesItOnce()
	{
		TripProgress trip = new TripProgress(store);
		trip.load();

		trip.noteStep(RotationStep.GO_DARK_SECOND);
		trip.noteStep(RotationStep.GO_DARK_SECOND);

		assertTrue(trip.isSecondLoadReached());
		assertEquals(Boolean.TRUE, store.saved);
		assertEquals(1, store.writes);
	}

	@Test
	public void finishingTheTripClearsTheSavedSecondLoad()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);
		trip.noteStep(RotationStep.CRAFT_REMAINING);
		int writesBefore = store.writes;

		trip.noteStep(RotationStep.MINE_FIRST);

		assertFalse(trip.isSecondLoadReached());
		assertEquals(Boolean.FALSE, store.saved);
		assertEquals(writesBefore + 1, store.writes);
	}

	@Test
	public void aCrossCheckThatClearsWritesFalseOnce()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);
		int writesBefore = store.writes;

		trip.crossCheck(carrying(0, 0, 0, true));
		trip.crossCheck(carrying(0, 0, 0, true));

		assertFalse(trip.isSecondLoadReached());
		assertEquals(Boolean.FALSE, store.saved);
		assertEquals(writesBefore + 1, store.writes);
	}

	@Test
	public void aCrossCheckThatKeepsWritesNothing()
	{
		TripProgress trip = secondLoadOn(ACCOUNT);
		int writesBefore = store.writes;

		trip.crossCheck(carrying(0, 12, 60, true));

		assertTrue(trip.isSecondLoadReached());
		assertEquals(writesBefore, store.writes);
	}

	@Test
	public void anInventoryNotYetLoadedIsNotCrossChecked()
	{
		// The first ticks after login scan an unloaded inventory as empty, which must not read as "Trip over".
		TripProgress trip = secondLoadOn(ACCOUNT);
		int writesBefore = store.writes;

		trip.crossCheck(carrying(0, 0, 0, false));

		assertTrue(trip.isSecondLoadReached());
		assertEquals(Boolean.TRUE, store.saved);
		assertEquals(writesBefore, store.writes);
	}

	@Test
	public void aProfileSwitchAfterLoginReadsTheNewProfilesSavedSecondLoad()
	{
		// LOGGED_IN read the previous profile, which had nothing saved; the account's own profile arrives later.
		TripProgress trip = new TripProgress(store);
		trip.loggedIn(ACCOUNT);
		store.saved = true;

		trip.profileChanged();

		assertTrue(trip.isSecondLoadReached());
		assertEquals(0, store.writes);
	}

	@Test
	public void aProfileThatAgreesWithMemoryKeepsTheTrip()
	{
		// A same-account relog or world hop can re-post the profile; the Trip held since #63 must survive it.
		TripProgress trip = secondLoadOn(ACCOUNT);
		int writesBefore = store.writes;

		trip.profileChanged();

		assertTrue(trip.isSecondLoadReached());
		assertEquals(RotationStep.GO_ALTAR, trip.getLastStep());
		assertEquals(writesBefore, store.writes);
	}

	@Test
	public void aProfileThatDisagreesWithMemoryStartsItsOwnTrip()
	{
		// Memory is written through, so a different saved value means this Trip belongs to another profile.
		TripProgress trip = secondLoadOn(ACCOUNT);
		int writesBefore = store.writes;
		store.saved = null;

		trip.profileChanged();

		assertFalse(trip.isSecondLoadReached());
		assertEquals(RotationStep.IDLE, trip.getLastStep());
		assertEquals(writesBefore, store.writes);
	}

	@Test
	public void aSameAccountRelogAfterAProfileSwitchKeepsTheReloadedFlag()
	{
		TripProgress trip = new TripProgress(store);
		trip.loggedIn(ACCOUNT);
		store.saved = true;
		trip.profileChanged();

		trip.loggedIn(ACCOUNT);

		assertTrue(trip.isSecondLoadReached());
	}

	@Test
	public void relogAtTheBloodAltarClearsALostOneClick()
	{
		TripProgress trip = oneClickLostOn(ACCOUNT);

		relogAt(trip, ZeahRcArea.BLOOD_ALTAR_STAND);

		assertFalse(trip.isOneClickLost());
	}

	@Test
	public void relogAtTheDarkAltarKeepsOneClickLost()
	{
		// It restores One-click for this Trip only, so the Blood Altar relog is still needed.
		TripProgress trip = oneClickLostOn(ACCOUNT);

		relogAt(trip, ZeahRcArea.DARK_APPROACH);
		trip.noteTile(ZeahRcArea.BLOOD_ALTAR_STAND);

		assertTrue(trip.isOneClickLost());
	}

	@Test
	public void walkingToTheBloodAltarKeepsOneClickLost()
	{
		TripProgress trip = oneClickLostOn(ACCOUNT);

		trip.noteTile(ZeahRcArea.BLOOD_ALTAR_STAND);

		assertTrue(trip.isOneClickLost());
	}

	@Test
	public void theLoginTileIsTheFirstOneSeen()
	{
		TripProgress trip = oneClickLostOn(ACCOUNT);

		trip.loggingOut();
		trip.loggedIn(ACCOUNT);
		trip.noteTile(null);
		trip.noteTile(ZeahRcArea.BLOOD_ALTAR_STAND);

		assertFalse(trip.isOneClickLost());
	}

	@Test
	public void finishingTheCraftKeepsOneClickLostUntilANewFirstLoad()
	{
		TripProgress trip = oneClickLostOn(ACCOUNT);

		trip.crossCheck(carrying(0, 0, 0, true));
		trip.noteStep(RotationStep.RETURN_TO_MINE);
		assertTrue(trip.isOneClickLost());

		trip.noteStep(RotationStep.MINE_FIRST);
		trip.crossCheck(carrying(1, 0, 0, true));
		assertFalse(trip.isOneClickLost());
	}

	@Test
	public void anotherAccountDoesNotInheritALostOneClick()
	{
		TripProgress trip = oneClickLostOn(ACCOUNT);

		trip.loggedIn(OTHER_ACCOUNT);

		assertFalse(trip.isOneClickLost());
	}

	private TripProgress oneClickLostOn(long account)
	{
		TripProgress trip = secondLoadOn(account);
		trip.noteTile(ZeahRcArea.DARK_APPROACH);
		trip.noteOneClickLost();
		return trip;
	}

	private static void relogAt(TripProgress trip, WorldPoint tile)
	{
		trip.loggingOut();
		trip.loggedIn(ACCOUNT);
		trip.noteTile(tile);
	}

	private TripProgress secondLoadOn(long account)
	{
		TripProgress trip = new TripProgress(store);
		trip.loggedIn(account);
		trip.noteStep(RotationStep.GO_DARK_SECOND);
		trip.noteStep(RotationStep.GO_ALTAR);
		return trip;
	}

	private static InventorySnapshot carrying(int dense, int dark, int fragments, boolean loaded)
	{
		int used = dense + dark + (fragments > 0 ? 1 : 0);
		return new InventorySnapshot(
			dense, dark, fragments, SLOTS - used, true, true, false, false, true, false, -1, true,
			fragments > 0, 0, 0, false, loaded);
	}

	/** Stands in for the account's RS-profile config. */
	private static final class MemoryStore implements TripProgress.Store
	{
		private Boolean saved;
		private int writes;

		@Override
		public Boolean read()
		{
			return saved;
		}

		@Override
		public void write(boolean value)
		{
			saved = value;
			writes++;
		}
	}
}
