package com.zeahrchelper.overlay;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class StatusOverlayTest
{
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
