package com.zeahrchelper;

import com.google.gson.Gson;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class RouteCatalogueTest
{
	private final RouteCatalogue catalogue = new RouteCatalogue(new Gson());

	@Test
	public void loadsTheCommittedRoutesForEveryLegAndTier()
	{
		catalogue.load();

		for (Leg leg : Leg.values())
		{
			for (AgilityTier tier : AgilityTier.values())
			{
				List<WorldPoint> route = catalogue.route(leg, tier.getMinAgility());
				assertTrue(leg + " " + tier + " has no Route", route.size() > 1);
				assertEquals(leg.start(), route.get(0));
				assertEquals(leg.standTile(), route.get(route.size() - 1));
			}
		}
	}

	@Test
	public void eachAgilityLevelGetsItsTiersRoute()
	{
		catalogue.load();

		// Soul's return hops the boulder from 49 on.
		assertEquals(catalogue.route(Leg.SOUL_TO_MINE_SOUTH, 1), catalogue.route(Leg.SOUL_TO_MINE_SOUTH, 48));
		assertNotEquals(catalogue.route(Leg.SOUL_TO_MINE_SOUTH, 48), catalogue.route(Leg.SOUL_TO_MINE_SOUTH, 49));
		assertEquals(catalogue.route(Leg.SOUL_TO_MINE_SOUTH, 99), catalogue.route(Leg.SOUL_TO_MINE_SOUTH, 120));
	}

	@Test
	public void aMissingResourceLeavesTheCatalogueEmpty()
	{
		catalogue.load(null);

		assertTrue(catalogue.route(Leg.DARK_TO_BLOOD, 99).isEmpty());
	}

	@Test
	public void anUnreadableResourceLeavesTheCatalogueEmpty()
	{
		catalogue.load(new ByteArrayInputStream("{\"routes\": [oops".getBytes(StandardCharsets.UTF_8)));

		assertTrue(catalogue.route(Leg.DARK_TO_BLOOD, 99).isEmpty());
	}

	@Test
	public void anUnknownLegIsSkippedAndTheRestStillLoad()
	{
		String json = "{\"routes\":["
			+ "{\"leg\":\"NO_SUCH_LEG\",\"minAgility\":1,\"maxAgility\":99,\"tiles\":[1,2,3,4]},"
			+ "{\"leg\":\"DARK_TO_BLOOD\",\"minAgility\":1,\"maxAgility\":99,\"tiles\":[1718,3882,1717,3881]}]}";
		catalogue.load(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));

		assertEquals(List.of(new WorldPoint(1718, 3882, 0), new WorldPoint(1717, 3881, 0)),
			catalogue.route(Leg.DARK_TO_BLOOD, 50));
	}
}
