package com.zeahrchelper;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.coords.WorldPoint;

/**
 * Offline model of the client's scene reloads, for checking that Routes keep One-click (#60, #28).
 * The loaded scene is 104 tiles square from its base. A reload fires when the player's tile is
 * within 16 tiles of its edge on either axis; the new base on each axis is
 * {@code ((coord >> 3) - 6) << 3}, the same as on login or a world hop. Matches the in-game log.
 */
final class SceneRebuild
{
	static final int SIZE = 104;
	static final int MARGIN = 16;

	private SceneRebuild()
	{
	}

	/** The base a login or world hop on the tile loads. */
	static Base login(WorldPoint tile)
	{
		return new Base(axisBase(tile.getX()), axisBase(tile.getY()));
	}

	/** The new base if standing on the tile reloads the scene from {@code base}, otherwise null. */
	static Base reloadAt(WorldPoint tile, Base base)
	{
		return base.reloadsAt(tile) ? login(tile) : null;
	}

	/** Walks the tiles in order from {@code start}, giving the base after each step. */
	static List<Base> walk(Base start, List<WorldPoint> tiles)
	{
		List<Base> bases = new ArrayList<>();
		Base base = start;
		for (WorldPoint tile : tiles)
		{
			Base next = reloadAt(tile, base);
			if (next != null)
			{
				base = next;
			}
			bases.add(base);
		}
		return bases;
	}

	private static int axisBase(int coord)
	{
		return ((coord >> 3) - 6) << 3;
	}

	/** The south-west corner of the loaded scene. */
	static final class Base
	{
		private final int x;
		private final int y;

		Base(int x, int y)
		{
			this.x = x;
			this.y = y;
		}

		boolean reloadsAt(WorldPoint tile)
		{
			return nearEdge(tile.getX() - x) || nearEdge(tile.getY() - y);
		}

		/** Whether the Blood Altar's south-west footprint tile lies in the loaded scene. */
		boolean hasBloodAltar()
		{
			return contains(ZeahRcArea.BLOOD_ALTAR_FOOTPRINT_SW);
		}

		boolean contains(WorldPoint tile)
		{
			int dx = tile.getX() - x;
			int dy = tile.getY() - y;
			return dx >= 0 && dx < SIZE && dy >= 0 && dy < SIZE;
		}

		private static boolean nearEdge(int offset)
		{
			return offset < MARGIN || offset >= SIZE - MARGIN;
		}

		@Override
		public boolean equals(Object o)
		{
			return o instanceof Base && ((Base) o).x == x && ((Base) o).y == y;
		}

		@Override
		public int hashCode()
		{
			return 31 * x + y;
		}

		@Override
		public String toString()
		{
			return "(" + x + ", " + y + ")";
		}
	}
}
