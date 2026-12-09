package com.zeahrchelper.overlay;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import org.junit.Test;

public class MinimapClipTest
{
	@Test
	public void outlineCoversTheMaskAndNotTheCorners()
	{
		BufferedImage mask = new BufferedImage(100, 100, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = mask.createGraphics();
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, 100, 100);
		g.setColor(Color.WHITE);
		g.fillOval(10, 10, 80, 80);
		g.dispose();

		Polygon outline = MinimapClip.outline(mask);

		assertTrue(outline.contains(50, 50));
		assertTrue(outline.contains(50, 12));
		assertTrue(outline.contains(12, 50));
		assertTrue(outline.contains(88, 50));
		assertFalse(outline.contains(2, 2));
		assertFalse(outline.contains(97, 97));
		assertFalse(outline.contains(15, 15));
	}

	@Test
	public void blankMaskHasNoOutline()
	{
		BufferedImage mask = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);

		assertNull(MinimapClip.outline(mask));
	}
}
