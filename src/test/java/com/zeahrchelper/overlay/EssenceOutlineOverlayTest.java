package com.zeahrchelper.overlay;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EssenceOutlineOverlayTest
{
	@Test
	public void showsWithTheReminderOnInBloodModeInTheAreaAndNoActiveEssence()
	{
		assertTrue(EssenceOutlineOverlay.shows(true, true, true, true));
	}

	@Test
	public void hiddenWhenAnEssenceIsActive()
	{
		assertFalse(EssenceOutlineOverlay.shows(true, true, true, false));
	}

	@Test
	public void hiddenInSoulMode()
	{
		assertFalse(EssenceOutlineOverlay.shows(true, false, true, true));
	}

	@Test
	public void hiddenOutsideTheArea()
	{
		assertFalse(EssenceOutlineOverlay.shows(true, true, false, true));
	}

	@Test
	public void hiddenWithTheReminderOff()
	{
		assertFalse(EssenceOutlineOverlay.shows(false, true, true, true));
	}
}
