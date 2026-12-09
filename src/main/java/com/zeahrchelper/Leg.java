package com.zeahrchelper;

import java.util.List;
import lombok.Getter;
import net.runelite.api.coords.WorldPoint;

/**
 * One walk of the Trip between two of its fixed places (see GLOSSARY.md). The waypoints run in
 * walking order: the first is where the Leg starts and the last is the stand tile at its
 * destination. Each Leg's tile-by-tile Route is generated offline into {@code routes.json}.
 */
@Getter
public enum Leg
{
	MINE_SOUTH_TO_DARK(ZeahRcArea.DARK_ALTAR,
		ZeahRcArea.MINE_STAND,
		ZeahRcArea.DARK_APPROACH,
		ZeahRcArea.DARK_ALTAR),
	MINE_NORTH_TO_DARK(ZeahRcArea.DARK_ALTAR,
		ZeahRcArea.NORTH_RUNESTONE_STAND,
		ZeahRcArea.DARK_APPROACH,
		ZeahRcArea.DARK_ALTAR),
	DARK_TO_MINE_SOUTH(ZeahRcArea.RUNESTONE_SOUTH,
		ZeahRcArea.DARK_ALTAR,
		ZeahRcArea.MINE_STAND),
	DARK_TO_MINE_NORTH(ZeahRcArea.RUNESTONE_NORTH,
		ZeahRcArea.DARK_ALTAR,
		ZeahRcArea.NORTH_RUNESTONE_STAND),
	/** West around the ridge, then south-east to the altar. Captured in-game from venerate to altar click. */
	DARK_TO_BLOOD(ZeahRcArea.BLOOD_ALTAR,
		ZeahRcArea.DARK_ALTAR,
		new WorldPoint(1701, 3880, 0),
		new WorldPoint(1674, 3879, 0),
		new WorldPoint(1659, 3881, 0),
		new WorldPoint(1661, 3863, 0),
		new WorldPoint(1675, 3859, 0),
		new WorldPoint(1731, 3856, 0),
		new WorldPoint(1735, 3849, 0),
		new WorldPoint(1735, 3828, 0),
		new WorldPoint(1728, 3826, 0),
		new WorldPoint(1717, 3826, 0),
		ZeahRcArea.BLOOD_ALTAR_STAND),
	/** North-east crystal path. Its last shaping point is where the altar typically comes into the loaded scene. */
	DARK_TO_SOUL(ZeahRcArea.SOUL_ALTAR,
		ZeahRcArea.DARK_ALTAR,
		new WorldPoint(1725, 3890, 0),
		new WorldPoint(1741, 3891, 0),
		new WorldPoint(1758, 3897, 0),
		new WorldPoint(1786, 3895, 0),
		new WorldPoint(1796, 3892, 0),
		ZeahRcArea.SOUL_ALTAR_STAND),
	BLOOD_TO_MINE_SOUTH(ZeahRcArea.RUNESTONE_SOUTH,
		ZeahRcArea.BLOOD_ALTAR_STAND,
		ZeahRcArea.MINE_STAND),
	BLOOD_TO_MINE_NORTH(ZeahRcArea.RUNESTONE_NORTH,
		ZeahRcArea.BLOOD_ALTAR_STAND,
		ZeahRcArea.NORTH_RUNESTONE_STAND),
	SOUL_TO_MINE_SOUTH(ZeahRcArea.RUNESTONE_SOUTH,
		ZeahRcArea.SOUL_ALTAR_STAND,
		ZeahRcArea.MINE_STAND),
	SOUL_TO_MINE_NORTH(ZeahRcArea.RUNESTONE_NORTH,
		ZeahRcArea.SOUL_ALTAR_STAND,
		ZeahRcArea.NORTH_RUNESTONE_STAND);

	/** The object the Leg walks to (a runestone or an altar), not the tile the player stands on. */
	private final WorldPoint destination;
	/** Start, shaping points, then the stand tile, in walking order. */
	private final List<WorldPoint> waypoints;

	Leg(WorldPoint destination, WorldPoint... waypoints)
	{
		this.destination = destination;
		this.waypoints = List.of(waypoints);
	}

	public WorldPoint start()
	{
		return waypoints.get(0);
	}

	public WorldPoint standTile()
	{
		return waypoints.get(waypoints.size() - 1);
	}

	/** The waypoints between the start and the stand tile. */
	public List<WorldPoint> shapingPoints()
	{
		return List.copyOf(waypoints.subList(1, waypoints.size() - 1));
	}
}
