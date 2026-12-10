package com.zeahrchelper.overlay;

import com.zeahrchelper.EssenceAlerts;
import com.zeahrchelper.ZeahRcHelperConfig;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.widgets.WidgetItem;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.client.ui.overlay.components.TextComponent;

/**
 * Outlines an inactive blood essence and labels it "Activate" while no essence is active, with
 * the same cue as an unknown fragment stack's "Check". Highlight only.
 */
public class EssenceOutlineOverlay extends WidgetItemOverlay
{
	private final EssenceAlerts essenceAlerts;
	private final ZeahRcHelperConfig config;
	private final TextComponent text = new TextComponent();

	@Inject
	private EssenceOutlineOverlay(EssenceAlerts essenceAlerts, ZeahRcHelperConfig config)
	{
		this.essenceAlerts = essenceAlerts;
		this.config = config;
		showOnInventory();
	}

	/**
	 * Whether the cue shows: "Blood essence reminder" is on and no essence is active. The no-active
	 * flag already means the player is in the Arceuus rune-crafting area in Blood mode.
	 */
	static boolean shows(boolean reminderOn, boolean noActiveEssence)
	{
		return reminderOn && noActiveEssence;
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem itemWidget)
	{
		if (itemId != ItemID.BLOOD_ESSENCE_INACTIVE
			|| !shows(config.bloodEssenceReminder(), essenceAlerts.isNoActiveEssence()))
		{
			return;
		}

		net.runelite.api.Point location = itemWidget.getCanvasLocation();
		if (location == null)
		{
			return;
		}

		InventoryCue.drawOutline(graphics, itemWidget, InventoryCue.WARN);
		InventoryCue.drawLabel(graphics, text, location, "Activate", InventoryCue.WARN);
	}
}
