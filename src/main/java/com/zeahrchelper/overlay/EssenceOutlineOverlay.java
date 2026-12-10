package com.zeahrchelper.overlay;

import com.zeahrchelper.EssenceAlerts;
import com.zeahrchelper.RcMode;
import com.zeahrchelper.RotationHelper;
import com.zeahrchelper.ZeahRcArea;
import com.zeahrchelper.ZeahRcHelperConfig;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.Client;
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
	private final RotationHelper rotationHelper;
	private final Client client;
	private final TextComponent text = new TextComponent();

	@Inject
	private EssenceOutlineOverlay(EssenceAlerts essenceAlerts, ZeahRcHelperConfig config,
		RotationHelper rotationHelper, Client client)
	{
		this.essenceAlerts = essenceAlerts;
		this.config = config;
		this.rotationHelper = rotationHelper;
		this.client = client;
		showOnInventory();
	}

	/**
	 * Whether the cue shows: "Blood essence reminder" is on, the resolved mode is Blood, the player
	 * is in the Arceuus rune-crafting area and no essence is active.
	 */
	static boolean shows(boolean reminderOn, boolean bloodMode, boolean inArea, boolean noActiveEssence)
	{
		return reminderOn && bloodMode && inArea && noActiveEssence;
	}

	@Override
	public void renderItemOverlay(Graphics2D graphics, int itemId, WidgetItem itemWidget)
	{
		if (itemId != ItemID.BLOOD_ESSENCE_INACTIVE
			|| !shows(config.bloodEssenceReminder(),
				rotationHelper.getResolvedMode() == RcMode.BLOOD,
				ZeahRcArea.isInArceuusRc(client),
				essenceAlerts.isNoActiveEssence()))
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
