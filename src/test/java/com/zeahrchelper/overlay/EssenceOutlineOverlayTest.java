package com.zeahrchelper.overlay;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class EssenceOutlineOverlayTest
{
	@Test
	public void showsWithTheReminderOnAndNoActiveEssence()
	{
		assertTrue(EssenceOutlineOverlay.shows(true, true));
	}

	@Test
	public void hiddenWhenAnEssenceIsActive()
	{
		assertFalse(EssenceOutlineOverlay.shows(true, false));
	}

	@Test
	public void hiddenWithTheReminderOff()
	{
		assertFalse(EssenceOutlineOverlay.shows(false, true));
	}
}
