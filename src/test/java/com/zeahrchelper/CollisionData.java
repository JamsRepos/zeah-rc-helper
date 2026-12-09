package com.zeahrchelper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import net.runelite.api.coords.WorldPoint;

/**
 * Reads the Shortest Path collision regions copied into test resources
 * ({@code com/zeahrchelper/collision/}, see the README there). Written to match Shortest Path's
 * {@code SplitFlagMap.get} and {@code CollisionMap} at commit a640a09; it does not depend on
 * Shortest Path.
 *
 * <p>Each region file is the raw bytes of a {@link BitSet}: four flags per tile, laid out as
 * {@code (plane * 64 * 64 + localY * 64 + localX) * 4 + flag}. Flag 0 is set when the tile's north
 * edge is open, flag 1 when its east edge is open. Flags 2 and 3 mark wall edges and are not used.
 */
final class CollisionData
{
	static final String RESOURCE_DIR = "/com/zeahrchelper/collision/";
	private static final int REGION_SIZE = 64;
	private static final int FLAG_COUNT = 4;
	private static final int BITS_PER_PLANE = REGION_SIZE * REGION_SIZE * FLAG_COUNT;
	private static final int FLAG_NORTH = 0;
	private static final int FLAG_EAST = 1;
	private static final int MIN_REGION_X = 25;
	private static final int MAX_REGION_X = 28;
	private static final int MIN_REGION_Y = 59;
	private static final int MAX_REGION_Y = 61;

	/** World-tile bounds covered by the regions: x from {@code MIN_X}, {@code WIDTH} wide, and so on. */
	static final int MIN_X = MIN_REGION_X * REGION_SIZE;
	static final int MIN_Y = MIN_REGION_Y * REGION_SIZE;
	static final int WIDTH = (MAX_REGION_X - MIN_REGION_X + 1) * REGION_SIZE;
	static final int HEIGHT = (MAX_REGION_Y - MIN_REGION_Y + 1) * REGION_SIZE;

	private final Map<Integer, BitSet> regions;

	private CollisionData(Map<Integer, BitSet> regions)
	{
		this.regions = regions;
	}

	/** Loads the 12 Arceuus regions (25..28 x 59..61) from test resources. */
	static CollisionData load()
	{
		Map<Integer, BitSet> regions = new HashMap<>();
		for (int rx = MIN_REGION_X; rx <= MAX_REGION_X; rx++)
		{
			for (int ry = MIN_REGION_Y; ry <= MAX_REGION_Y; ry++)
			{
				String name = RESOURCE_DIR + rx + "_" + ry;
				try (InputStream in = CollisionData.class.getResourceAsStream(name))
				{
					if (in == null)
					{
						throw new IllegalStateException("Missing collision region " + name);
					}
					regions.put(key(rx, ry), BitSet.valueOf(in.readAllBytes()));
				}
				catch (IOException e)
				{
					throw new UncheckedIOException(e);
				}
			}
		}
		return new CollisionData(regions);
	}

	/** A tile is walkable when at least one of its edges is open, as in Shortest Path. */
	boolean isWalkable(WorldPoint p)
	{
		int x = p.getX();
		int y = p.getY();
		int z = p.getPlane();
		return n(x, y, z) || s(x, y, z) || e(x, y, z) || w(x, y, z);
	}

	/**
	 * Whether one step of {@code (dx, dy)}, each in -1..1, is allowed from {@code from}. A diagonal
	 * step needs both side steps to be open, as in Shortest Path's {@code CollisionMap}.
	 */
	boolean canStep(WorldPoint from, int dx, int dy)
	{
		int x = from.getX();
		int y = from.getY();
		int z = from.getPlane();
		if (dx == 0 && dy == 1)
		{
			return n(x, y, z);
		}
		if (dx == 0 && dy == -1)
		{
			return s(x, y, z);
		}
		if (dx == 1 && dy == 0)
		{
			return e(x, y, z);
		}
		if (dx == -1 && dy == 0)
		{
			return w(x, y, z);
		}
		if (dx == 1 && dy == 1)
		{
			return n(x, y, z) && e(x, y + 1, z) && e(x, y, z) && n(x + 1, y, z);
		}
		if (dx == -1 && dy == 1)
		{
			return n(x, y, z) && w(x, y + 1, z) && w(x, y, z) && n(x - 1, y, z);
		}
		if (dx == 1 && dy == -1)
		{
			return s(x, y, z) && e(x, y - 1, z) && e(x, y, z) && s(x + 1, y, z);
		}
		if (dx == -1 && dy == -1)
		{
			return s(x, y, z) && w(x, y - 1, z) && w(x, y, z) && s(x - 1, y, z);
		}
		return false;
	}

	private boolean n(int x, int y, int z)
	{
		return get(x, y, z, FLAG_NORTH);
	}

	private boolean s(int x, int y, int z)
	{
		return n(x, y - 1, z);
	}

	private boolean e(int x, int y, int z)
	{
		return get(x, y, z, FLAG_EAST);
	}

	private boolean w(int x, int y, int z)
	{
		return e(x - 1, y, z);
	}

	private boolean get(int x, int y, int z, int flag)
	{
		BitSet bits = regions.get(key(x / REGION_SIZE, y / REGION_SIZE));
		if (bits == null || z < 0)
		{
			return false;
		}
		int planeCount = (bits.size() + BITS_PER_PLANE - 1) / BITS_PER_PLANE;
		if (z >= planeCount)
		{
			return false;
		}
		int local = z * REGION_SIZE * REGION_SIZE
			+ (y % REGION_SIZE) * REGION_SIZE
			+ (x % REGION_SIZE);
		return bits.get(local * FLAG_COUNT + flag);
	}

	private static int key(int regionX, int regionY)
	{
		return (regionX << 16) | regionY;
	}
}
