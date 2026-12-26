package com.zeahrchelper;

import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.coords.WorldPoint;

/**
 * Arceuus blood/soul runecrafting locations. Tiles are standing/click tiles for highlights;
 * they can be refined in-game if a highlight is a square off.
 */
public final class ZeahRcArea
{
	/** Dense essence mine, south runestone. */
	public static final WorldPoint RUNESTONE_SOUTH = new WorldPoint(1761, 3853, 0);
	/** Dense essence mine, north runestone. */
	public static final WorldPoint RUNESTONE_NORTH = new WorldPoint(1761, 3873, 0);
	public static final List<WorldPoint> RUNESTONES = List.of(RUNESTONE_SOUTH, RUNESTONE_NORTH);
	public static final WorldPoint MINE_STAND = new WorldPoint(1762, 3854, 0);
	/**
	 * Stand tile for the north runestone: south of the rock (about 1762..1766 x 3872..3876 in the
	 * collision data), on the mine-pocket side every Leg arrives from. Kept off the x 1761 column so
	 * it isn't within 4 tiles of the Dark-side walk along the ridge.
	 */
	public static final WorldPoint NORTH_RUNESTONE_STAND = new WorldPoint(1764, 3871, 0);
	public static final WorldPoint DARK_ALTAR = new WorldPoint(1718, 3882, 0);
	public static final WorldPoint BLOOD_ALTAR = new WorldPoint(1717, 3829, 0);
	/** South-west tile of the Blood Altar object's 4x4 footprint, read from the scene in game. */
	public static final WorldPoint BLOOD_ALTAR_FOOTPRINT_SW = new WorldPoint(1716, 3829, 0);
	public static final int BLOOD_ALTAR_FOOTPRINT_SIZE = 4;
	/**
	 * Stand tile south of the Blood Altar, where the Dark Altar walk arrives. Picked from the collision
	 * data. Also the tile marked for the relog that keeps One-click on later Trips; see ADR-0003.
	 */
	public static final WorldPoint BLOOD_ALTAR_STAND = new WorldPoint(1717, 3827, 0);
	/**
	 * Where to reach before touching the Dark Altar on a blood trip: four tiles south of it. The
	 * nearest tile to the Dark Altar from which the Blood Altar can still be clicked. A relog here
	 * restores One-click for one Trip only (one on the Dark Altar's own tile doesn't restore it), so
	 * the relog hint marks {@link #BLOOD_ALTAR_STAND} instead. The walk in from the mine
	 * reloads the scene before here, at x 1727 or 1719; see ADR-0003.
	 */
	public static final WorldPoint DARK_APPROACH = new WorldPoint(1718, 3878, 0);
	public static final WorldPoint SOUL_ALTAR = new WorldPoint(1815, 3854, 0);
	/** Stand tile north of the Soul Altar, where the Dark Altar walk arrives. Picked from the collision data. */
	public static final WorldPoint SOUL_ALTAR_STAND = new WorldPoint(1815, 3856, 0);
	/** 73 Agility rock scramble (west, blood altar → mine, one-way). */
	public static final WorldPoint SHORTCUT = new WorldPoint(1743, 3854, 0);
	/** 69 Agility northern scramble (mine ↔ Dark Altar). */
	public static final WorldPoint NORTH_SHORTCUT = new WorldPoint(1760, 3873, 0);
	/** 52 Agility eastern scramble. */
	public static final WorldPoint EAST_SHORTCUT = new WorldPoint(1771, 3851, 0);
	/** 49 Agility boulder (soul approach → mine, one-way). */
	public static final WorldPoint BOULDER_SHORTCUT = new WorldPoint(1775, 3888, 0);

	/** Inclusive bounds for the Arceuus RC loop, including the west blood-altar walk. */
	private static final int AREA_MIN_X = 1650;
	private static final int AREA_MAX_X = 1836;
	private static final int AREA_MIN_Y = 3810;
	private static final int AREA_MAX_Y = 3908;
	/** The mine pocket's northmost row: the pocket end of the north scramble. */
	private static final int MINE_POCKET_MAX_Y = 3872;

	private ZeahRcArea()
	{
	}

	public static boolean isInArceuusRc(Client client)
	{
		WorldPoint loc = player(client);
		if (loc == null)
		{
			return false;
		}
		return loc.getX() >= AREA_MIN_X && loc.getX() <= AREA_MAX_X
			&& loc.getY() >= AREA_MIN_Y && loc.getY() <= AREA_MAX_Y;
	}

	public static boolean isAtMine(Client client)
	{
		WorldPoint loc = player(client);
		return loc != null && (loc.distanceTo(RUNESTONE_SOUTH) <= 10 || loc.distanceTo(RUNESTONE_NORTH) <= 10);
	}

	/**
	 * Whether the tile is inside the walled mine pocket, where the runestones are: within 10 tiles
	 * of one and reachable on foot without leaving that radius. Unlike the loose "at the mine"
	 * checks, this leaves out the Dark Altar side of the ridge, so a player at the top of the north
	 * scramble isn't counted as already in the mine. Checked against the collision data in tests.
	 */
	public static boolean isInMinePocket(WorldPoint tile)
	{
		if (tile == null || tile.getPlane() != 0
			|| tile.distanceTo(RUNESTONE_SOUTH) > 10 && tile.distanceTo(RUNESTONE_NORTH) > 10)
		{
			return false;
		}
		int x = tile.getX();
		int y = tile.getY();
		// North of the ridge, which the north scramble crosses from 3872 to 3874.
		if (y > MINE_POCKET_MAX_Y)
		{
			return false;
		}
		// The Dark Altar walk's west corner, outside the ridge.
		return x > 1752 || y < 3871;
	}

	public static boolean isAtDarkAltar(Client client)
	{
		return isAtDarkAltar(player(client));
	}

	public static boolean isAtDarkAltar(WorldPoint tile)
	{
		return tile != null && tile.distanceTo(DARK_ALTAR) <= 12;
	}

	public static boolean isAtBloodAltar(Client client)
	{
		return isAtBloodAltar(player(client));
	}

	public static boolean isAtBloodAltar(WorldPoint tile)
	{
		return tile != null && tile.distanceTo(BLOOD_ALTAR) <= 12;
	}

	public static boolean isAtSoulAltar(Client client)
	{
		WorldPoint loc = player(client);
		return loc != null && loc.distanceTo(SOUL_ALTAR) <= 12;
	}

	public static boolean isAtCraftAltar(Client client, RcMode mode)
	{
		return mode == RcMode.SOUL ? isAtSoulAltar(client) : isAtBloodAltar(client);
	}

	private static WorldPoint player(Client client)
	{
		if (client.getLocalPlayer() == null)
		{
			return null;
		}
		return client.getLocalPlayer().getWorldLocation();
	}
}
