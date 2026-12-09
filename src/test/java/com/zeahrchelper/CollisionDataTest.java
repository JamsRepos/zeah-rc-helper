package com.zeahrchelper;

import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class CollisionDataTest
{
	private static final CollisionData COLLISION = CollisionData.load();

	@Test
	public void tilesPlayersStandOnInGameAreWalkable()
	{
		assertTrue(COLLISION.isWalkable(ZeahRcArea.MINE_STAND));
		assertTrue(COLLISION.isWalkable(ZeahRcArea.DARK_ALTAR));
		assertTrue(COLLISION.isWalkable(ZeahRcArea.DARK_APPROACH));
		assertTrue(COLLISION.isWalkable(AgilityShortcut.WEST_73.getFrom()));
		assertTrue(COLLISION.isWalkable(AgilityShortcut.BOULDER_49.getTo()));
	}

	@Test
	public void blockedAndOutsideTilesAreNotWalkable()
	{
		// Inside the Blood Altar's 4x4 footprint.
		assertFalse(COLLISION.isWalkable(new WorldPoint(1717, 3830, 0)));
		// Outside the regions shipped in test resources.
		assertFalse(COLLISION.isWalkable(new WorldPoint(3200, 3200, 0)));
	}

	@Test
	public void cannotStepIntoABlockedTile()
	{
		WorldPoint southOfAltar = new WorldPoint(1717, 3827, 0);
		assertTrue(COLLISION.isWalkable(southOfAltar));
		assertFalse(COLLISION.canStep(southOfAltar, 0, 1));
		assertTrue(COLLISION.canStep(southOfAltar, 0, -1));
	}
}
