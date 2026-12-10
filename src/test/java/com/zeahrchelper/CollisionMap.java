package com.zeahrchelper;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.runelite.api.coords.WorldPoint;

/**
 * Prints a box of the collision data as text, to check the geometry before setting a tile or row
 * limit in a spec, ticket or Leg. Run it with
 * {@code ./gradlew collisionMap -Pbox=minX,minY,maxX,maxY [-Pleg=LEG]}.
 *
 * <p>Rows run north first. {@code #} is blocked and {@code .} open. With a Leg, it prints one map
 * per Agility tier: {@code *} is the Route and {@code R} a tile where walking it reloads the scene,
 * starting from a login at the Leg's start (see {@link SceneRebuild}).
 */
final class CollisionMap
{
	private final CollisionData collision;

	CollisionMap(CollisionData collision)
	{
		this.collision = collision;
	}

	public static void main(String[] args)
	{
		if (args.length < 4)
		{
			throw new IllegalArgumentException("Usage: CollisionMap minX minY maxX maxY [LEG]");
		}
		int minX = Integer.parseInt(args[0].trim());
		int minY = Integer.parseInt(args[1].trim());
		int maxX = Integer.parseInt(args[2].trim());
		int maxY = Integer.parseInt(args[3].trim());
		CollisionData collision = CollisionData.load();
		CollisionMap map = new CollisionMap(collision);
		if (args.length < 5 || args[4].isBlank())
		{
			System.out.print(map.render(minX, minY, maxX, maxY, List.of(), null));
			return;
		}
		Leg leg = Leg.valueOf(args[4].trim());
		RouteGenerator generator = new RouteGenerator(collision);
		for (AgilityTier tier : AgilityTier.values())
		{
			System.out.println(leg + " on " + tier + " (Agility " + tier.getMinAgility() + "-" + tier.getMaxAgility() + ")");
			System.out.print(map.render(minX, minY, maxX, maxY, generator.route(leg, tier), SceneRebuild.login(leg.start())));
		}
	}

	/**
	 * The box as text, north row first, each row headed by its y. Marks the Route's tiles, and
	 * where walking it from {@code start} reloads the scene; pass a null start to mark no reloads.
	 */
	String render(int minX, int minY, int maxX, int maxY, List<WorldPoint> route, SceneRebuild.Base start)
	{
		Set<WorldPoint> onRoute = new HashSet<>(route);
		Set<WorldPoint> reloads = new HashSet<>();
		if (start != null)
		{
			List<SceneRebuild.Base> bases = SceneRebuild.walk(start, route);
			SceneRebuild.Base before = start;
			for (int i = 0; i < route.size(); i++)
			{
				if (!bases.get(i).equals(before))
				{
					reloads.add(route.get(i));
				}
				before = bases.get(i);
			}
		}

		StringBuilder sb = new StringBuilder();
		sb.append("     x ").append(minX).append('\n');
		for (int y = maxY; y >= minY; y--)
		{
			sb.append(y).append(' ');
			for (int x = minX; x <= maxX; x++)
			{
				WorldPoint tile = new WorldPoint(x, y, 0);
				if (reloads.contains(tile))
				{
					sb.append('R');
				}
				else if (onRoute.contains(tile))
				{
					sb.append('*');
				}
				else
				{
					sb.append(collision.isWalkable(tile) ? '.' : '#');
				}
			}
			sb.append('\n');
		}
		return sb.toString();
	}
}
