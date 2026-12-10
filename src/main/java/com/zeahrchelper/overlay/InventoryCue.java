package com.zeahrchelper.overlay;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Stroke;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.components.TextComponent;

/**
 * Draws an inventory item cue: a pulsing outline and a small label on the item. Shared so every
 * cue (the fragment "Check", the blood essence "Activate") looks and pulses the same.
 */
final class InventoryCue
{
	/** Draws the same attention as StatusOverlay's warning lines - visible even with the panel off. */
	static final Color WARN = new Color(255, 168, 76);

	private static final int TEXT_OFFSET_Y = 15;
	private static final int PULSE_MS = 1200;
	private static final Stroke BORDER_STROKE = new BasicStroke(2);

	private InventoryCue()
	{
	}

	/** Outlines the item with a breathing pulse in the given colour. */
	static void drawOutline(Graphics2D graphics, WidgetItem itemWidget, Color color)
	{
		Rectangle bounds = itemWidget.getCanvasBounds();
		Stroke original = graphics.getStroke();
		graphics.setStroke(BORDER_STROKE);
		graphics.setColor(pulse(color));
		graphics.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
		graphics.setStroke(original);
	}

	/** Draws the label on the item, where the game draws a stack count, in the small RuneScape font. */
	static void drawLabel(Graphics2D graphics, TextComponent text, WidgetItem itemWidget,
		String label, Color color)
	{
		Rectangle bounds = itemWidget.getCanvasBounds();
		graphics.setFont(FontManager.getRunescapeSmallFont());
		text.setText(label);
		text.setColor(color);
		text.setPosition(new Point(bounds.x, bounds.y + TEXT_OFFSET_Y));
		text.render(graphics);
	}

	/** Same breathing pulse as NextClickOverlay's highlights, so the cue draws the eye. */
	private static Color pulse(Color base)
	{
		long t = System.currentTimeMillis() % PULSE_MS;
		float phase = t < PULSE_MS / 2
			? t / (float) (PULSE_MS / 2)
			: (PULSE_MS - t) / (float) (PULSE_MS / 2);
		int alpha = 120 + (int) (phase * 135);
		return new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
	}
}
