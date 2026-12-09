package com.zeahrchelper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;

/**
 * Generates each {@link Leg}'s Route per {@link AgilityTier} offline from the Shortest Path
 * collision data in test resources, and writes {@code routes.json}. Run it with
 * {@code ./gradlew generateRoutes}.
 *
 * <p>The only hops are the shortcuts the Leg names, on the tiers it takes them. Every other gap
 * between consecutive stops is walked with a deterministic A*: 8 directions, a
 * diagonal step only when both side steps are open (Shortest Path's rule). A Route always has the
 * fewest steps; among those it takes the one with the fewest diagonal steps, so lines run straight
 * where they can. Neighbours are always tried in the same order. Ties in the open set break on
 * distance to the goal, then on the order nodes were found, so the same input always gives the
 * same Route.
 */
final class RouteGenerator
{
	static final String SOURCE = "shortest-path a640a09";
	static final String RESOURCE = "/com/zeahrchelper/routes.json";

	/** Neighbour order: N, NE, E, SE, S, SW, W, NW, as in Shortest Path's walking mask. */
	private static final int[] DX = {0, 1, 1, 1, 0, -1, -1, -1};
	private static final int[] DY = {1, 1, 0, -1, -1, -1, 0, 1};

	/**
	 * A step costs {@code STEP}, plus 1 if it is diagonal. A Route has far fewer than {@code STEP}
	 * steps, so the step count always decides first and the diagonal count only breaks ties.
	 */
	private static final int STEP = 1000;

	/** Search bounds: the tiles the collision regions cover. */
	private static final int MIN_X = CollisionData.MIN_X;
	private static final int MIN_Y = CollisionData.MIN_Y;
	private static final int WIDTH = CollisionData.WIDTH;
	private static final int HEIGHT = CollisionData.HEIGHT;

	private final CollisionData collision;

	RouteGenerator(CollisionData collision)
	{
		this.collision = collision;
	}

	public static void main(String[] args) throws IOException
	{
		if (args.length != 1)
		{
			throw new IllegalArgumentException("Usage: RouteGenerator <path to routes.json>");
		}
		Path out = Path.of(args[0]);
		Files.write(out, new RouteGenerator(CollisionData.load()).json().getBytes(StandardCharsets.UTF_8));
		System.out.println("Wrote the Routes of " + Leg.values().length + " Legs to " + out);
	}

	/** The Route for a Leg on a tier: its stops joined tile by tile, hopping each shortcut the tier allows. */
	List<WorldPoint> route(Leg leg, AgilityTier tier)
	{
		return route(leg, tier, Set.of());
	}

	/**
	 * As {@link #route(Leg, AgilityTier)}, but walking past the {@code skipped} shortcuts as if the tier
	 * didn't allow them. Used to check offline that each shortcut a Leg names shortens its walk.
	 */
	List<WorldPoint> route(Leg leg, AgilityTier tier, Set<AgilityShortcut> skipped)
	{
		List<WorldPoint> tiles = new ArrayList<>();
		for (Leg.Stop stop : leg.getStops())
		{
			AgilityShortcut shortcut = stop.getShortcut();
			if (!stop.usedOn(tier) || shortcut != null && skipped.contains(shortcut))
			{
				continue;
			}
			WorldPoint entry = stop.entry();
			if (tiles.isEmpty())
			{
				tiles.add(entry);
			}
			else
			{
				List<WorldPoint> gap = walk(List.of(tiles.get(tiles.size() - 1), entry));
				tiles.addAll(gap.subList(1, gap.size()));
			}
			if (shortcut != null)
			{
				tiles.add(stop.exit());
			}
		}
		return tiles;
	}

	/** Joins consecutive waypoints with walked tiles; fails loudly if any gap can't be walked. */
	List<WorldPoint> walk(List<WorldPoint> waypoints)
	{
		for (WorldPoint waypoint : waypoints)
		{
			if (!collision.isWalkable(waypoint))
			{
				throw new IllegalStateException("Waypoint " + waypoint + " is on a blocked tile");
			}
		}
		List<WorldPoint> tiles = new ArrayList<>();
		tiles.add(waypoints.get(0));
		for (int i = 1; i < waypoints.size(); i++)
		{
			List<WorldPoint> gap = search(waypoints.get(i - 1), waypoints.get(i));
			tiles.addAll(gap.subList(1, gap.size()));
		}
		return tiles;
	}

	/**
	 * The whole Route resource as compact JSON, in {@link Leg} order. Each Leg has one entry per run
	 * of neighbouring tiers that give the same Route, covering those tiers' whole Agility range.
	 */
	String json()
	{
		StringBuilder sb = new StringBuilder();
		sb.append("{\"source\":\"").append(SOURCE).append("\",\"routes\":[");
		boolean first = true;
		AgilityTier[] tiers = AgilityTier.values();
		for (Leg leg : Leg.values())
		{
			int t = 0;
			while (t < tiers.length)
			{
				List<WorldPoint> tiles = route(leg, tiers[t]);
				int last = t;
				while (last + 1 < tiers.length && route(leg, tiers[last + 1]).equals(tiles))
				{
					last++;
				}
				if (!first)
				{
					sb.append(',');
				}
				first = false;
				appendEntry(sb, leg, tiers[t].getMinAgility(), tiers[last].getMaxAgility(), tiles);
				t = last + 1;
			}
		}
		sb.append("]}\n");
		return sb.toString();
	}

	private static void appendEntry(StringBuilder sb, Leg leg, int minAgility, int maxAgility, List<WorldPoint> tiles)
	{
		sb.append("{\"leg\":\"").append(leg.name())
			.append("\",\"minAgility\":").append(minAgility)
			.append(",\"maxAgility\":").append(maxAgility)
			.append(",\"tiles\":[");
		for (int i = 0; i < tiles.size(); i++)
		{
			if (i > 0)
			{
				sb.append(',');
			}
			sb.append(tiles.get(i).getX()).append(',').append(tiles.get(i).getY());
		}
		sb.append("]}");
	}

	private List<WorldPoint> search(WorldPoint from, WorldPoint to)
	{
		if (from.getPlane() != 0 || to.getPlane() != 0 || !inBounds(from.getX(), from.getY())
			|| !inBounds(to.getX(), to.getY()))
		{
			throw new IllegalStateException("Waypoints must be on plane 0 inside the collision regions: "
				+ from + " -> " + to);
		}

		int[] cost = new int[WIDTH * HEIGHT];
		int[] parent = new int[WIDTH * HEIGHT];
		Arrays.fill(cost, Integer.MAX_VALUE);
		Arrays.fill(parent, -1);
		boolean[] closed = new boolean[WIDTH * HEIGHT];
		PriorityQueue<Node> open = new PriorityQueue<>(Comparator
			.comparingInt((Node n) -> n.f)
			.thenComparingInt(n -> n.h)
			.thenComparingLong(n -> n.seq));
		long seq = 0;

		int start = index(from.getX(), from.getY());
		int goal = index(to.getX(), to.getY());
		cost[start] = 0;
		open.add(new Node(start, heuristic(from.getX(), from.getY(), to), heuristic(from.getX(), from.getY(), to), seq++));

		while (!open.isEmpty())
		{
			Node node = open.poll();
			if (closed[node.index])
			{
				continue;
			}
			if (node.index == goal)
			{
				return trace(parent, goal);
			}
			closed[node.index] = true;

			int x = MIN_X + node.index % WIDTH;
			int y = MIN_Y + node.index / WIDTH;
			WorldPoint here = new WorldPoint(x, y, 0);
			for (int d = 0; d < DX.length; d++)
			{
				int nx = x + DX[d];
				int ny = y + DY[d];
				if (!inBounds(nx, ny) || !collision.canStep(here, DX[d], DY[d]))
				{
					continue;
				}
				int next = index(nx, ny);
				int nextCost = cost[node.index] + STEP + (DX[d] != 0 && DY[d] != 0 ? 1 : 0);
				if (closed[next] || nextCost >= cost[next])
				{
					continue;
				}
				cost[next] = nextCost;
				parent[next] = node.index;
				int h = heuristic(nx, ny, to);
				open.add(new Node(next, nextCost + h, h, seq++));
			}
		}
		throw new IllegalStateException("No walkable path from " + from + " to " + to);
	}

	private static List<WorldPoint> trace(int[] parent, int goal)
	{
		List<WorldPoint> tiles = new ArrayList<>();
		for (int i = goal; i != -1; i = parent[i])
		{
			tiles.add(new WorldPoint(MIN_X + i % WIDTH, MIN_Y + i / WIDTH, 0));
		}
		Collections.reverse(tiles);
		return tiles;
	}

	/** Chebyshev distance in step units: never more than the true cost, and consistent. */
	private static int heuristic(int x, int y, WorldPoint to)
	{
		return STEP * Math.max(Math.abs(x - to.getX()), Math.abs(y - to.getY()));
	}

	private static boolean inBounds(int x, int y)
	{
		return x >= MIN_X && x < MIN_X + WIDTH && y >= MIN_Y && y < MIN_Y + HEIGHT;
	}

	private static int index(int x, int y)
	{
		return (y - MIN_Y) * WIDTH + (x - MIN_X);
	}

	private static final class Node
	{
		private final int index;
		private final int f;
		private final int h;
		private final long seq;

		private Node(int index, int f, int h, long seq)
		{
			this.index = index;
			this.f = f;
			this.h = h;
			this.seq = seq;
		}
	}
}
