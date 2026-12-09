package com.zeahrchelper;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.coords.WorldPoint;

/**
 * The fixed Routes, read once from the {@code routes.json} resource the generator writes offline.
 * If the resource is missing or can't be read, the catalogue stays empty and the plugin draws a
 * straight line to the destination instead, so a broken resource never means no path at all.
 */
@Slf4j
@Singleton
public class RouteCatalogue
{
	private static final String RESOURCE = "/com/zeahrchelper/routes.json";

	private final Gson gson;
	private volatile Map<Leg, List<Entry>> routes = Collections.emptyMap();

	@Inject
	RouteCatalogue(Gson gson)
	{
		this.gson = gson;
	}

	/** Reads the bundled resource. Call once on plugin start-up. */
	void load()
	{
		load(RouteCatalogue.class.getResourceAsStream(RESOURCE));
	}

	/** Reads Routes from {@code in}, or leaves the catalogue empty when it's null or unreadable. */
	void load(InputStream in)
	{
		if (in == null)
		{
			log.warn("Route resource {} is missing; paths will be straight lines", RESOURCE);
			routes = Collections.emptyMap();
			return;
		}
		try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8))
		{
			routes = index(gson.fromJson(reader, RouteFile.class));
		}
		catch (IOException | JsonParseException e)
		{
			log.warn("Route resource {} can't be read; paths will be straight lines", RESOURCE, e);
			routes = Collections.emptyMap();
		}
	}

	/** The Leg's Route for a base Agility level, in walking order, or an empty list if there is none. */
	public List<WorldPoint> route(Leg leg, int baseAgility)
	{
		List<Entry> entries = routes.get(leg);
		if (entries == null)
		{
			return Collections.emptyList();
		}
		int level = Math.max(1, Math.min(99, baseAgility));
		for (Entry entry : entries)
		{
			if (level >= entry.minAgility && level <= entry.maxAgility)
			{
				return entry.tiles;
			}
		}
		return Collections.emptyList();
	}

	private static Map<Leg, List<Entry>> index(RouteFile file)
	{
		Map<Leg, List<Entry>> byLeg = new EnumMap<>(Leg.class);
		if (file == null || file.routes == null)
		{
			log.warn("Route resource {} has no routes; paths will be straight lines", RESOURCE);
			return byLeg;
		}
		for (RouteJson json : file.routes)
		{
			Leg leg = legNamed(json.leg);
			if (leg == null || json.tiles == null || json.tiles.length < 4 || json.tiles.length % 2 != 0)
			{
				log.warn("Skipping unusable route entry for leg {}", json.leg);
				continue;
			}
			List<WorldPoint> tiles = new ArrayList<>(json.tiles.length / 2);
			for (int i = 0; i < json.tiles.length; i += 2)
			{
				tiles.add(new WorldPoint(json.tiles[i], json.tiles[i + 1], 0));
			}
			byLeg.computeIfAbsent(leg, k -> new ArrayList<>())
				.add(new Entry(json.minAgility, json.maxAgility, Collections.unmodifiableList(tiles)));
		}
		return byLeg;
	}

	private static Leg legNamed(String name)
	{
		for (Leg leg : Leg.values())
		{
			if (leg.name().equals(name))
			{
				return leg;
			}
		}
		return null;
	}

	private static final class Entry
	{
		private final int minAgility;
		private final int maxAgility;
		private final List<WorldPoint> tiles;

		private Entry(int minAgility, int maxAgility, List<WorldPoint> tiles)
		{
			this.minAgility = minAgility;
			this.maxAgility = maxAgility;
			this.tiles = tiles;
		}
	}

	/** The resource's shape, as Gson reads it. */
	private static final class RouteFile
	{
		private List<RouteJson> routes;
	}

	private static final class RouteJson
	{
		private String leg;
		private int minAgility;
		private int maxAgility;
		private int[] tiles;
	}
}
