package com.zeahrchelper;

import java.util.ArrayList;
import java.util.List;
import net.runelite.api.coords.WorldPoint;

/**
 * Expands a path of turn points into consecutive single tiles, so overlays can skip
 * only the tiles they can't project instead of a whole long segment.
 */
public final class PathTiles
{
	private PathTiles()
	{
	}

	/**
	 * Returns the path as consecutive tiles, each one step (Chebyshev 1) from the one before.
	 * Gaps are filled diagonally first, then straight. Agility hops and plane changes are kept
	 * as single jumps, and equal neighbouring points are collapsed. A {@code null} path, or one
	 * with fewer than two points, is returned as is.
	 */
	public static List<WorldPoint> expand(List<WorldPoint> path)
	{
		if (path == null || path.size() < 2)
		{
			return path;
		}

		List<WorldPoint> tiles = new ArrayList<>(path.size());
		WorldPoint last = null;
		for (WorldPoint next : path)
		{
			if (next == null || next.equals(last))
			{
				continue;
			}
			if (last != null && last.getPlane() == next.getPlane() && !AgilityShortcut.hopBetween(last, next))
			{
				int x = last.getX();
				int y = last.getY();
				while (x != next.getX() || y != next.getY())
				{
					x += Integer.signum(next.getX() - x);
					y += Integer.signum(next.getY() - y);
					if (x != next.getX() || y != next.getY())
					{
						tiles.add(new WorldPoint(x, y, next.getPlane()));
					}
				}
			}
			tiles.add(next);
			last = next;
		}
		return tiles;
	}

	/**
	 * Remembers the last expansion against the path list's identity. The helper hands out a new
	 * list at most once per game tick, so per-frame callers expand at most once per tick.
	 */
	public static final class Cache
	{
		private List<WorldPoint> source;
		private List<WorldPoint> tiles;

		public List<WorldPoint> expand(List<WorldPoint> path)
		{
			if (path != source)
			{
				source = path;
				tiles = PathTiles.expand(path);
			}
			return tiles;
		}
	}
}
