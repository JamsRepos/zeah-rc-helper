package com.zeahrchelper;

import java.util.List;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class SceneRebuildTest
{
	@Test
	public void reproducesTheInGameLogAt99Agility()
	{
		// Tile at reload, old base, new base, altar loaded: from the in-game log (#60).
		assertReload(1727, 3879, base(1712, 3800), base(1672, 3824), true);
		assertReload(1760, 3876, base(1672, 3824), base(1712, 3824), true);
		assertReload(1686, 3880, base(1672, 3824), base(1632, 3832), false);
		assertReload(1721, 3857, base(1632, 3832), base(1672, 3808), true);
		assertReload(1760, 3849, base(1672, 3808), base(1712, 3800), true);
	}

	@Test
	public void noReloadWhileTheTileIsMoreThan16TilesInsideTheScene()
	{
		assertNull(SceneRebuild.reloadAt(tile(1728, 3816), base(1712, 3800)));
		assertNull(SceneRebuild.reloadAt(tile(1799, 3887), base(1712, 3800)));
	}

	@Test
	public void loginAtTheDarkApproachKeepsTheBloodAltar()
	{
		SceneRebuild.Base base = SceneRebuild.login(ZeahRcArea.DARK_APPROACH);

		assertEquals(base(1664, 3824), base);
		assertTrue(base.hasBloodAltar());
	}

	@Test
	public void loginAtTheDarkAltarLosesTheBloodAltar()
	{
		SceneRebuild.Base base = SceneRebuild.login(ZeahRcArea.DARK_ALTAR);

		assertEquals(base(1664, 3832), base);
		assertFalse(base.hasBloodAltar());
	}

	@Test
	public void walkReportsTheBaseAfterEachStep()
	{
		List<SceneRebuild.Base> bases = SceneRebuild.walk(base(1712, 3800),
			List.of(tile(1729, 3879), tile(1728, 3879), tile(1727, 3879), tile(1726, 3879)));

		assertEquals(List.of(base(1712, 3800), base(1712, 3800), base(1672, 3824), base(1672, 3824)), bases);
	}

	private static void assertReload(int x, int y, SceneRebuild.Base old, SceneRebuild.Base expected, boolean altar)
	{
		SceneRebuild.Base next = SceneRebuild.reloadAt(tile(x, y), old);
		assertEquals("reload at " + x + "," + y, expected, next);
		assertEquals("altar after reload at " + x + "," + y, altar, next.hasBloodAltar());
	}

	private static SceneRebuild.Base base(int x, int y)
	{
		return new SceneRebuild.Base(x, y);
	}

	private static WorldPoint tile(int x, int y)
	{
		return new WorldPoint(x, y, 0);
	}
}
