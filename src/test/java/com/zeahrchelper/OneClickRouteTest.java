package com.zeahrchelper;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import org.junit.Test;

/**
 * The Blood mine to Dark Altar Routes keep One-click (#60): walked from every base a Trip can leave
 * at the mine, they arrive at the Dark Altar with the Blood Altar loaded, and any reload on the way
 * fires at least 3 rows inside the last safe row, so a tile or two off the line still keeps it, or
 * on a {@link #RELOG_HINT_ONLY} tier, against the wall as far south as the ridge allows.
 */
public class OneClickRouteTest
{
	/** The northmost row a reload can fire on and still load the Blood Altar. */
	private static final int LAST_SAFE_Y = 3879;
	/** Three rows inside {@link #LAST_SAFE_Y}, so a tile or two off the line still keeps One-click. */
	private static final int MAX_RELOAD_Y = LAST_SAFE_Y - 3;

	/**
	 * Tiers whose Routes can't keep the 3-row margin, so a player a row off the line may lose
	 * One-click and get the relog hint. That is every tier: the mine leaves base x 1712 (or 1704),
	 * which reloads on crossing x 1727 (or 1719) heading west. West of x 1731 the ridge blocks every
	 * row up to 3876, and x 1724-1729 up to 3878, so no walk to the Dark Altar crosses those columns
	 * south of y 3879 (3878 at x 1719). Round the ridge to the south is 467 tiles, not 84-166, and
	 * reloads at (1686, 3880), losing the altar anyway. Their Routes must still reload against the
	 * wall, unable to step south: the safest the geometry allows. Listed tier by tier, so a tier
	 * whose geometry changes can be taken off and held to the margin again.
	 */
	private static final Set<AgilityTier> RELOG_HINT_ONLY = EnumSet.of(
		AgilityTier.TIER_1, AgilityTier.TIER_2, AgilityTier.TIER_3, AgilityTier.TIER_4, AgilityTier.TIER_5);

	private static final CollisionData COLLISION = CollisionData.load();
	private static final RouteGenerator GENERATOR = new RouteGenerator(COLLISION);

	private static final List<Leg> MINE_TO_DARK = List.of(Leg.MINE_SOUTH_TO_DARK, Leg.MINE_NORTH_TO_DARK);

	@Test
	public void everyMineToDarkRouteArrivesWithTheBloodAltarLoaded()
	{
		List<String> failures = new ArrayList<>();
		for (AgilityTier tier : AgilityTier.values())
		{
			Map<WorldPoint, Set<SceneRebuild.Base>> basesAtTheMine = basesLeftAtTheMine(tier);
			for (Leg leg : MINE_TO_DARK)
			{
				for (SceneRebuild.Base start : basesAtTheMine.get(leg.start()))
				{
					String failure = check(leg, tier, start);
					if (failure != null)
					{
						failures.add(failure);
					}
				}
			}
		}
		if (!failures.isEmpty())
		{
			fail(String.join("\n", failures));
		}
	}

	@Test
	public void threeTripsFromALoginAtTheMineKeepOneClickOnEverySecondVenerate()
	{
		for (AgilityTier tier : AgilityTier.values())
		{
			for (Leg goDark : MINE_TO_DARK)
			{
				Leg back = goDark == Leg.MINE_SOUTH_TO_DARK ? Leg.DARK_TO_MINE_SOUTH : Leg.DARK_TO_MINE_NORTH;
				Leg home = goDark == Leg.MINE_SOUTH_TO_DARK ? Leg.BLOOD_TO_MINE_SOUTH : Leg.BLOOD_TO_MINE_NORTH;
				SceneRebuild.Base base = SceneRebuild.login(goDark.start());
				for (int trip = 1; trip <= 3; trip++)
				{
					base = walk(goDark, tier, base);
					base = walk(back, tier, base);
					base = walk(goDark, tier, base);
					assertTrue(goDark + " on " + tier + ", Trip " + trip + ": GO_DARK_SECOND arrives at base " + base
						+ " without the Blood Altar", base.hasBloodAltar());
					base = walk(Leg.DARK_TO_BLOOD, tier, base);
					base = walk(home, tier, base);
				}
			}
		}
	}

	/** Null if the Route keeps One-click from the start base, otherwise why not. */
	private static String check(Leg leg, AgilityTier tier, SceneRebuild.Base start)
	{
		List<WorldPoint> route = GENERATOR.route(leg, tier);
		List<SceneRebuild.Base> bases = SceneRebuild.walk(start, route);
		String from = leg + " on " + tier + " from " + start + ": ";
		SceneRebuild.Base before = start;
		for (int i = 0; i < route.size(); i++)
		{
			SceneRebuild.Base after = bases.get(i);
			WorldPoint tile = route.get(i);
			if (!after.equals(before) && tile.getY() > MAX_RELOAD_Y)
			{
				if (!RELOG_HINT_ONLY.contains(tier) || tile.getY() > LAST_SAFE_Y)
				{
					return from + "reloads at " + tile + ", north of y "
						+ (RELOG_HINT_ONLY.contains(tier) ? LAST_SAFE_Y : MAX_RELOAD_Y);
				}
				if (COLLISION.canStep(tile, 0, -1))
				{
					return from + "reloads at " + tile + ", not against the wall: it can step south";
				}
			}
			before = after;
		}
		if (!before.hasBloodAltar())
		{
			return from + "arrives at base " + before + " without the Blood Altar";
		}
		return null;
	}

	/**
	 * Every base a Trip can leave at each runestone's stand tile: a login there, or what the walks
	 * into the mine leave there (back from the Dark Altar, back from the Blood Altar, across the
	 * pocket from the other runestone), from every base those walks can start from, until no new
	 * base turns up.
	 */
	private static Map<WorldPoint, Set<SceneRebuild.Base>> basesLeftAtTheMine(AgilityTier tier)
	{
		Set<SceneRebuild.Base> south = new LinkedHashSet<>();
		Set<SceneRebuild.Base> north = new LinkedHashSet<>();
		Set<SceneRebuild.Base> dark = new LinkedHashSet<>();
		Set<SceneRebuild.Base> blood = new LinkedHashSet<>();
		south.add(SceneRebuild.login(ZeahRcArea.MINE_STAND));
		north.add(SceneRebuild.login(ZeahRcArea.NORTH_RUNESTONE_STAND));
		dark.add(SceneRebuild.login(ZeahRcArea.DARK_ALTAR));
		dark.add(SceneRebuild.login(ZeahRcArea.DARK_APPROACH));
		blood.add(SceneRebuild.login(ZeahRcArea.BLOOD_ALTAR_STAND));

		List<WorldPoint> southToNorth = GENERATOR.walk(List.of(ZeahRcArea.MINE_STAND, ZeahRcArea.NORTH_RUNESTONE_STAND));
		List<WorldPoint> northToSouth = GENERATOR.walk(List.of(ZeahRcArea.NORTH_RUNESTONE_STAND, ZeahRcArea.MINE_STAND));
		boolean grew = true;
		while (grew)
		{
			grew = false;
			for (SceneRebuild.Base base : List.copyOf(south))
			{
				grew |= dark.add(walk(Leg.MINE_SOUTH_TO_DARK, tier, base));
				grew |= north.add(last(SceneRebuild.walk(base, southToNorth)));
			}
			for (SceneRebuild.Base base : List.copyOf(north))
			{
				grew |= dark.add(walk(Leg.MINE_NORTH_TO_DARK, tier, base));
				grew |= south.add(last(SceneRebuild.walk(base, northToSouth)));
			}
			for (SceneRebuild.Base base : List.copyOf(dark))
			{
				grew |= south.add(walk(Leg.DARK_TO_MINE_SOUTH, tier, base));
				grew |= north.add(walk(Leg.DARK_TO_MINE_NORTH, tier, base));
				grew |= blood.add(walk(Leg.DARK_TO_BLOOD, tier, base));
			}
			for (SceneRebuild.Base base : List.copyOf(blood))
			{
				grew |= south.add(walk(Leg.BLOOD_TO_MINE_SOUTH, tier, base));
				grew |= north.add(walk(Leg.BLOOD_TO_MINE_NORTH, tier, base));
			}
		}
		return Map.of(ZeahRcArea.MINE_STAND, south, ZeahRcArea.NORTH_RUNESTONE_STAND, north);
	}

	/** The base after walking the Leg's Route on the tier from {@code start}. */
	private static SceneRebuild.Base walk(Leg leg, AgilityTier tier, SceneRebuild.Base start)
	{
		return last(SceneRebuild.walk(start, GENERATOR.route(leg, tier)));
	}

	private static SceneRebuild.Base last(List<SceneRebuild.Base> bases)
	{
		return bases.get(bases.size() - 1);
	}
}
