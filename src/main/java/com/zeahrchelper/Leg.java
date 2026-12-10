package com.zeahrchelper;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/**
 * One walk of the Trip between two of its fixed places (see GLOSSARY.md). Its stops run in walking
 * order: the first is where the Leg starts and the last is the stand tile at its destination. In
 * between are shaping points and the Agility shortcuts the Leg takes, each at a fixed place. At an
 * {@link AgilityTier} that allows a shortcut, its entry and exit tiles join the Route as a hop;
 * below that tier the Route walks between the surrounding stops. Each Leg's tile-by-tile Route per
 * tier is generated offline into {@code routes.json}.
 */
public enum Leg
{
	/**
	 * East scramble out of the mine pocket; from 69 the north scramble instead (83 steps, not 115).
	 * Hugs the ridge's south wall into the Dark Altar, along y 3878 from x 1722, so the scene
	 * reload on the way fires as far south as the rock allows and keeps the Blood Altar loaded.
	 */
	MINE_SOUTH_TO_DARK(ZeahRcArea.DARK_ALTAR,
		at(ZeahRcArea.MINE_STAND),
		hop(AgilityShortcut.EAST_52).until(AgilityShortcut.NORTH_69),
		hop(AgilityShortcut.NORTH_69),
		at(1722, 3878),
		at(ZeahRcArea.DARK_APPROACH),
		at(ZeahRcArea.DARK_ALTAR)),
	// EAST_52 left out: it walks 145 steps, not 132. Hugs the wall as MINE_SOUTH_TO_DARK does.
	MINE_NORTH_TO_DARK(ZeahRcArea.DARK_ALTAR,
		at(ZeahRcArea.NORTH_RUNESTONE_STAND),
		hop(AgilityShortcut.NORTH_69),
		at(1722, 3878),
		at(ZeahRcArea.DARK_APPROACH),
		at(ZeahRcArea.DARK_ALTAR)),
	/** East scramble into the mine pocket; from 69 the north scramble instead (79 steps, not 111). */
	DARK_TO_MINE_SOUTH(ZeahRcArea.RUNESTONE_SOUTH,
		at(ZeahRcArea.DARK_ALTAR),
		hopBack(AgilityShortcut.NORTH_69),
		hopBack(AgilityShortcut.EAST_52).until(AgilityShortcut.NORTH_69),
		at(ZeahRcArea.MINE_STAND)),
	// EAST_52 left out: it walks 141 steps, not 128.
	DARK_TO_MINE_NORTH(ZeahRcArea.RUNESTONE_NORTH,
		at(ZeahRcArea.DARK_ALTAR),
		hopBack(AgilityShortcut.NORTH_69),
		at(ZeahRcArea.NORTH_RUNESTONE_STAND)),
	/**
	 * West around the ridge, then south-east to the altar. Captured in-game from venerate to altar
	 * click. No shortcuts: the walk is shaped to keep the Blood Altar loaded, and WEST_73 is one-way
	 * the other way.
	 */
	DARK_TO_BLOOD(ZeahRcArea.BLOOD_ALTAR,
		at(ZeahRcArea.DARK_ALTAR),
		at(1701, 3880),
		at(1674, 3879),
		at(1659, 3881),
		at(1661, 3863),
		at(1675, 3859),
		at(1731, 3856),
		at(1735, 3849),
		at(1735, 3828),
		at(1728, 3826),
		at(1717, 3826),
		at(ZeahRcArea.BLOOD_ALTAR_STAND)),
	/** North-east crystal path. Its last shaping point is where the altar typically comes into the loaded scene. */
	// EAST_52 left out: it is far south of the crystal path; taking it walks 387 steps, not 138.
	DARK_TO_SOUL(ZeahRcArea.SOUL_ALTAR,
		at(ZeahRcArea.DARK_ALTAR),
		at(1725, 3890),
		at(1741, 3891),
		at(1758, 3897),
		at(1786, 3895),
		at(1796, 3892),
		at(ZeahRcArea.SOUL_ALTAR_STAND)),
	/**
	 * Below 73 the walk goes round by the Dark Altar: in by the east scramble, from 69 by the north
	 * scramble (263 steps, not 295). From 73 the west scramble alone (59 steps, not 188 with the
	 * north scramble too).
	 */
	BLOOD_TO_MINE_SOUTH(ZeahRcArea.RUNESTONE_SOUTH,
		at(ZeahRcArea.BLOOD_ALTAR_STAND),
		hop(AgilityShortcut.WEST_73),
		hopBack(AgilityShortcut.NORTH_69).until(AgilityShortcut.WEST_73),
		hopBack(AgilityShortcut.EAST_52).until(AgilityShortcut.NORTH_69),
		at(ZeahRcArea.MINE_STAND)),
	/** The north scramble from 69 (236 steps, not 312), then from 73 the west scramble alone (67 steps, not 161). */
	// EAST_52 left out: it walks 325 steps, not 312.
	BLOOD_TO_MINE_NORTH(ZeahRcArea.RUNESTONE_NORTH,
		at(ZeahRcArea.BLOOD_ALTAR_STAND),
		hop(AgilityShortcut.WEST_73),
		hopBack(AgilityShortcut.NORTH_69).until(AgilityShortcut.WEST_73),
		at(ZeahRcArea.NORTH_RUNESTONE_STAND)),
	/** Boulder, then the east scramble; from 69 the north scramble instead (142 steps, not 145). */
	SOUL_TO_MINE_SOUTH(ZeahRcArea.RUNESTONE_SOUTH,
		at(ZeahRcArea.SOUL_ALTAR_STAND),
		hop(AgilityShortcut.BOULDER_49),
		hopBack(AgilityShortcut.NORTH_69),
		hopBack(AgilityShortcut.EAST_52).until(AgilityShortcut.NORTH_69),
		at(ZeahRcArea.MINE_STAND)),
	// EAST_52 left out: after the boulder it walks 175 steps, not 162.
	SOUL_TO_MINE_NORTH(ZeahRcArea.RUNESTONE_NORTH,
		at(ZeahRcArea.SOUL_ALTAR_STAND),
		hop(AgilityShortcut.BOULDER_49),
		hopBack(AgilityShortcut.NORTH_69),
		at(ZeahRcArea.NORTH_RUNESTONE_STAND));

	/** The object the Leg walks to (a runestone or an altar), not the tile the player stands on. */
	@Getter
	private final WorldPoint destination;
	/** Start, shaping points and shortcuts, then the stand tile, in walking order. */
	@Getter
	private final List<Stop> stops;

	Leg(WorldPoint destination, Stop... stops)
	{
		this.destination = destination;
		this.stops = List.of(stops);
	}

	public WorldPoint start()
	{
		return stops.get(0).getTile();
	}

	public WorldPoint standTile()
	{
		return stops.get(stops.size() - 1).getTile();
	}

	/** The fixed tiles the Leg passes through at every tier: start, shaping points, stand tile. */
	public List<WorldPoint> waypoints()
	{
		List<WorldPoint> tiles = new ArrayList<>();
		for (Stop stop : stops)
		{
			if (stop.getShortcut() == null)
			{
				tiles.add(stop.getTile());
			}
		}
		return tiles;
	}

	/** Whether this Leg's Route on the tier may hop from {@code from} straight to {@code to}. */
	public boolean hops(WorldPoint from, WorldPoint to, AgilityTier tier)
	{
		for (Stop stop : stops)
		{
			if (stop.getShortcut() != null && stop.usedOn(tier)
				&& stop.entry().equals(from) && stop.exit().equals(to))
			{
				return true;
			}
		}
		return false;
	}

	/** The hops this Leg takes on the tier, in the direction it takes them, for a Join search. */
	List<Pathfinder.Transport> transports(AgilityTier tier)
	{
		List<Pathfinder.Transport> out = new ArrayList<>();
		for (Stop stop : stops)
		{
			if (stop.getShortcut() != null && stop.usedOn(tier))
			{
				out.add(new Pathfinder.Transport(stop.entry(), stop.exit()));
			}
		}
		return out;
	}

	private static Stop at(WorldPoint tile)
	{
		return new Stop(tile, null, false, null);
	}

	private static Stop at(int x, int y)
	{
		return at(new WorldPoint(x, y, 0));
	}

	/** Takes a shortcut from its {@code from} tile to its {@code to} tile. */
	private static Stop hop(AgilityShortcut shortcut)
	{
		return new Stop(null, shortcut, false, null);
	}

	/** Takes a two-way shortcut from its {@code to} tile back to its {@code from} tile. */
	private static Stop hopBack(AgilityShortcut shortcut)
	{
		if (!shortcut.isBidirectional())
		{
			throw new IllegalArgumentException(shortcut + " is one-way");
		}
		return new Stop(null, shortcut, true, null);
	}

	/** A waypoint tile, or a shortcut taken in one direction. */
	@Getter
	public static final class Stop
	{
		/** The waypoint tile, or null for a shortcut. */
		private final WorldPoint tile;
		/** The shortcut, or null for a waypoint tile. */
		private final AgilityShortcut shortcut;
		private final boolean reverse;
		/** A later shortcut that replaces this one from its tier on, or null. */
		private final AgilityShortcut replacedBy;

		private Stop(WorldPoint tile, AgilityShortcut shortcut, boolean reverse, AgilityShortcut replacedBy)
		{
			this.tile = tile;
			this.shortcut = shortcut;
			this.reverse = reverse;
			this.replacedBy = replacedBy;
		}

		/** Takes this shortcut only on tiers that don't yet allow {@code replacement}. */
		private Stop until(AgilityShortcut replacement)
		{
			return new Stop(tile, shortcut, reverse, replacement);
		}

		/** Whether a Route on the tier passes this stop: always for a tile, and for a shortcut its tiers. */
		public boolean usedOn(AgilityTier tier)
		{
			return shortcut == null
				|| tier.allows(shortcut) && (replacedBy == null || !tier.allows(replacedBy));
		}

		/** Where the Route arrives: the waypoint tile, or the tile the shortcut is taken from. */
		public WorldPoint entry()
		{
			if (shortcut == null)
			{
				return tile;
			}
			return reverse ? shortcut.getTo() : shortcut.getFrom();
		}

		/** Where the Route carries on from: the waypoint tile, or the tile the shortcut lands on. */
		public WorldPoint exit()
		{
			if (shortcut == null)
			{
				return tile;
			}
			return reverse ? shortcut.getFrom() : shortcut.getTo();
		}
	}
}
