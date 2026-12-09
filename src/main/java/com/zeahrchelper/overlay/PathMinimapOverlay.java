package com.zeahrchelper.overlay;

import com.zeahrchelper.AgilityShortcut;
import com.zeahrchelper.HelperAction;
import com.zeahrchelper.PathTiles;
import com.zeahrchelper.RotationHelper;
import com.zeahrchelper.ZeahRcHelperConfig;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

public class PathMinimapOverlay extends Overlay
{
	/**
	 * Local-unit range passed to {@link Perspective#localToMinimap}. 256 tiles covers the whole
	 * Arceuus area (under 200 tiles across); the clip trims the line to the visible minimap.
	 */
	private static final int MINIMAP_RANGE = 256 * Perspective.LOCAL_TILE_SIZE;
	private static final Stroke PATH_OUTLINE = new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	private static final Stroke PATH_LINE = new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

	private final Client client;
	private final ZeahRcHelperConfig config;
	private final RotationHelper rotationHelper;
	private final MinimapClip minimapClip;
	private final PathTiles.Cache pathTiles = new PathTiles.Cache();

	@Inject
	private PathMinimapOverlay(
		Client client,
		ZeahRcHelperConfig config,
		RotationHelper rotationHelper,
		MinimapClip minimapClip)
	{
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
		setPriority(Overlay.PRIORITY_LOW);
		this.client = client;
		this.config = config;
		this.rotationHelper = rotationHelper;
		this.minimapClip = minimapClip;
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.enableHelper() || !config.pathDisplay().showsMinimap())
		{
			return null;
		}

		HelperAction action = rotationHelper.getCurrentAction();
		if (action == null || action.getPath() == null || action.getPath().size() < 2)
		{
			return null;
		}

		Shape clip = minimapClip.shape();
		if (clip == null)
		{
			return null;
		}

		Path2D.Float line = buildLine(pathTiles.expand(action.getPath()));
		if (line == null)
		{
			return null;
		}

		Color base = action.getColor() != null ? action.getColor() : Color.CYAN;
		Shape oldClip = graphics.getClip();
		Stroke oldStroke = graphics.getStroke();
		Object oldHint = graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
		try
		{
			graphics.clip(clip);
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			graphics.setStroke(PATH_OUTLINE);
			graphics.setColor(new Color(0, 0, 0, 140));
			graphics.draw(line);
			graphics.setStroke(PATH_LINE);
			graphics.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 220));
			graphics.draw(line);
		}
		finally
		{
			graphics.setClip(oldClip);
			graphics.setStroke(oldStroke);
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
				oldHint != null ? oldHint : RenderingHints.VALUE_ANTIALIAS_OFF);
		}
		return null;
	}

	/** A polyline from the player through every tile, broken only at Agility hops. */
	private Path2D.Float buildLine(List<WorldPoint> tiles)
	{
		Player player = client.getLocalPlayer();
		WorldView worldView = client.getTopLevelWorldView();
		if (worldView == null || tiles == null)
		{
			return null;
		}

		Path2D.Float line = new Path2D.Float();
		boolean started = false;
		WorldPoint prevTile = player == null ? null : player.getWorldLocation();
		if (player != null)
		{
			Point mini = toMinimap(player.getWorldLocation(), worldView, player);
			if (mini != null)
			{
				line.moveTo(mini.getX(), mini.getY());
				started = true;
			}
		}

		boolean pendingGap = false;
		for (WorldPoint tile : tiles)
		{
			Point mini = toMinimap(tile, worldView, player);
			if (mini == null)
			{
				pendingGap = true;
				prevTile = tile;
				continue;
			}
			boolean gap = pendingGap || AgilityShortcut.hopBetween(prevTile, tile);
			pendingGap = false;
			if (!started || gap)
			{
				line.moveTo(mini.getX(), mini.getY());
				started = true;
			}
			else
			{
				line.lineTo(mini.getX(), mini.getY());
			}
			prevTile = tile;
		}

		return started ? line : null;
	}

	private Point toMinimap(WorldPoint tile, WorldView worldView, Player player)
	{
		if (tile == null)
		{
			return null;
		}
		LocalPoint local = LocalPoint.fromWorld(worldView, tile);
		if (local == null && player != null && player.getWorldLocation() != null)
		{
			LocalPoint here = player.getLocalLocation();
			WorldPoint playerWorld = player.getWorldLocation();
			if (here != null && playerWorld.getPlane() == tile.getPlane())
			{
				int x = here.getX() + (tile.getX() - playerWorld.getX()) * Perspective.LOCAL_TILE_SIZE;
				int y = here.getY() + (tile.getY() - playerWorld.getY()) * Perspective.LOCAL_TILE_SIZE;
				local = new LocalPoint(x, y, worldView);
			}
		}
		if (local == null)
		{
			return null;
		}
		return Perspective.localToMinimap(client, local, MINIMAP_RANGE);
	}
}
