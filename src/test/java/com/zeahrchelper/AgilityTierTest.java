package com.zeahrchelper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class AgilityTierTest
{
	@Test
	public void baseAgilityMapsToTheRotationsTiers()
	{
		assertEquals(AgilityTier.TIER_1, AgilityTier.of(1));
		assertEquals(AgilityTier.TIER_1, AgilityTier.of(48));
		assertEquals(AgilityTier.TIER_2, AgilityTier.of(49));
		assertEquals(AgilityTier.TIER_2, AgilityTier.of(51));
		assertEquals(AgilityTier.TIER_3, AgilityTier.of(52));
		assertEquals(AgilityTier.TIER_3, AgilityTier.of(68));
		assertEquals(AgilityTier.TIER_4, AgilityTier.of(69));
		assertEquals(AgilityTier.TIER_4, AgilityTier.of(72));
		assertEquals(AgilityTier.TIER_5, AgilityTier.of(73));
		assertEquals(AgilityTier.TIER_5, AgilityTier.of(99));
	}

	@Test
	public void eachTierAllowsItsOwnShortcutAndTheOnesBelowIt()
	{
		assertFalse(AgilityTier.TIER_1.allows(AgilityShortcut.BOULDER_49));
		assertTrue(AgilityTier.TIER_2.allows(AgilityShortcut.BOULDER_49));
		assertFalse(AgilityTier.TIER_2.allows(AgilityShortcut.EAST_52));
		assertTrue(AgilityTier.TIER_3.allows(AgilityShortcut.EAST_52));
		assertFalse(AgilityTier.TIER_3.allows(AgilityShortcut.NORTH_69));
		assertTrue(AgilityTier.TIER_4.allows(AgilityShortcut.NORTH_69));
		assertFalse(AgilityTier.TIER_4.allows(AgilityShortcut.WEST_73));
		assertTrue(AgilityTier.TIER_5.allows(AgilityShortcut.WEST_73));
		assertTrue(AgilityTier.TIER_5.allows(AgilityShortcut.BOULDER_49));
	}
}
