package com.zeahrchelper.overlay;

import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.SpriteID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.game.SpriteManager;

/**
 * The on-screen shape of the minimap, for clipping the minimap path. Traced from the client's
 * minimap mask sprite, following the Shortest Path plugin's minimap clip (BSD-2).
 */
@Singleton
class MinimapClip
{
	private final Client client;
	private final SpriteManager spriteManager;

	private int cachedSpriteId = -1;
	private Rectangle cachedBounds;
	private Polygon cachedShape;

	@Inject
	MinimapClip(Client client, SpriteManager spriteManager)
	{
		this.client = client;
		this.spriteManager = spriteManager;
	}

	/**
	 * The minimap's outline in canvas coordinates, an ellipse until the mask sprite has loaded,
	 * or {@code null} when the minimap is hidden. Call on the client thread.
	 */
	Shape shape()
	{
		Widget widget = minimapWidget();
		if (widget == null || widget.isHidden())
		{
			return null;
		}
		Rectangle bounds = widget.getBounds();
		if (bounds == null || bounds.isEmpty())
		{
			return null;
		}

		int spriteId = client.isResized() ? SpriteID.RESIZE_MAP_MASK : SpriteID.FIXED_MAP_MASK;
		if (cachedShape != null && cachedSpriteId == spriteId && bounds.equals(cachedBounds))
		{
			return cachedShape;
		}

		BufferedImage mask = spriteManager.getSprite(spriteId, 0);
		Polygon outline = mask == null ? null : outline(mask);
		if (outline == null)
		{
			return new Ellipse2D.Double(bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight());
		}
		outline.translate(bounds.x, bounds.y);
		cachedSpriteId = spriteId;
		cachedBounds = new Rectangle(bounds);
		cachedShape = outline;
		return outline;
	}

	private Widget minimapWidget()
	{
		if (!client.isResized())
		{
			return client.getWidget(InterfaceID.Toplevel.MINIMAP);
		}
		if (client.getVarbitValue(VarbitID.RESIZABLE_STONE_ARRANGEMENT) == 1)
		{
			return client.getWidget(InterfaceID.ToplevelPreEoc.MINIMAP);
		}
		return client.getWidget(InterfaceID.ToplevelOsrsStretch.MINIMAP);
	}

	/**
	 * Traces the mask's inside area, row by row: down its left edge, then back up its right edge.
	 * The top-left pixel is taken as the outside colour. Returns {@code null} when nothing differs
	 * from it.
	 */
	static Polygon outline(BufferedImage mask)
	{
		int width = mask.getWidth();
		int height = mask.getHeight();
		int outside = mask.getRGB(0, 0);
		int[] left = new int[height];
		int[] right = new int[height];
		int[] rows = new int[height];
		int count = 0;

		for (int y = 0; y < height; y++)
		{
			int first = -1;
			int last = -1;
			for (int x = 0; x < width; x++)
			{
				if (mask.getRGB(x, y) != outside)
				{
					if (first < 0)
					{
						first = x;
					}
					last = x;
				}
			}
			if (first >= 0)
			{
				rows[count] = y;
				left[count] = first;
				right[count] = last + 1;
				count++;
			}
		}

		if (count == 0)
		{
			return null;
		}

		Polygon polygon = new Polygon();
		for (int i = 0; i < count; i++)
		{
			polygon.addPoint(left[i], rows[i]);
			polygon.addPoint(left[i], rows[i] + 1);
		}
		for (int i = count - 1; i >= 0; i--)
		{
			polygon.addPoint(right[i], rows[i] + 1);
			polygon.addPoint(right[i], rows[i]);
		}
		return polygon;
	}
}
