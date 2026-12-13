package com.zeahrchelper.overlay;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class StatusOverlayTest
{
	@Test
	public void missingOrInactiveEssenceStillNeedsAttentionWithLowChargesDisabled()
	{
		assertEquals("need one", StatusOverlay.essenceReminderText(false, false, null, 0));
		assertEquals("activate", StatusOverlay.essenceReminderText(false, true, null, 0));
	}

	@Test
	public void activeEssenceOnlyRemindsWithKnownLowChargesAndAPositiveThreshold()
	{
		assertEquals("100 charges", StatusOverlay.essenceReminderText(true, false, 100, 100));
		assertNull(StatusOverlay.essenceReminderText(true, true, 101, 100));
		assertNull(StatusOverlay.essenceReminderText(true, false, null, 100));
		assertNull(StatusOverlay.essenceReminderText(true, false, 0, 0));
	}

	@Test
	public void essenceGoesAboveNextWhileNoEssenceIsActive()
	{
		assertEquals(
			Arrays.asList("Essence", "Next", "detail"),
			StatusOverlay.placeEssence(Arrays.asList("Next", "detail"), "Essence", true));
	}

	@Test
	public void essenceStaysBelowNextWithAnActiveEssence()
	{
		assertEquals(
			Arrays.asList("Next", "detail", "Essence"),
			StatusOverlay.placeEssence(Arrays.asList("Next", "detail"), "Essence", false));
	}

	@Test
	public void noEssenceLineLeavesTheRotationLinesAlone()
	{
		assertEquals(
			Arrays.asList("Next", "detail"),
			StatusOverlay.placeEssence(Arrays.asList("Next", "detail"), null, true));
	}

	@Test
	public void essenceAloneWhenOutOfRotation()
	{
		assertEquals(
			Collections.singletonList("Essence"),
			StatusOverlay.placeEssence(Collections.emptyList(), "Essence", true));
	}
}
