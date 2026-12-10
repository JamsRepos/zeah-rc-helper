package com.zeahrchelper;

import java.util.List;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class CollisionMapTest
{
	private final CollisionMap map = new CollisionMap(CollisionData.load());

	@Test
	public void drawsTheBloodAltarFootprintAsBlocked()
	{
		// Its east column, x 1719, has an open edge, so Shortest Path's rule counts it walkable.
		assertEquals(String.join("\n",
			"     x 1716",
			"3830 ###",
			"3829 ###",
			""), map.render(1716, 3829, 1718, 3830, List.of(), null));
	}

	@Test
	public void drawsTheOpenRowSouthOfTheBloodAltar()
	{
		assertEquals(String.join("\n",
			"     x 1713",
			"3826 .....",
			""), map.render(1713, 3826, 1717, 3826, List.of(), null));
	}

	@Test
	public void marksTheRouteAndWhereItReloadsTheScene()
	{
		// From base (1712, 3800), heading west, the reload fires on crossing x 1727 (#60).
		List<WorldPoint> route = List.of(new WorldPoint(1729, 3879, 0), new WorldPoint(1728, 3879, 0),
			new WorldPoint(1727, 3879, 0), new WorldPoint(1726, 3879, 0));

		String drawn = map.render(1725, 3879, 1730, 3879, route, new SceneRebuild.Base(1712, 3800));

		assertEquals(String.join("\n",
			"     x 1725",
			"3879 .*R**.",
			""), drawn);
	}
}
