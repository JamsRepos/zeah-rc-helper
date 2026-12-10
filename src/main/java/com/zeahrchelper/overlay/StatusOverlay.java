package com.zeahrchelper.overlay;

import com.zeahrchelper.EssenceAlerts;
import com.zeahrchelper.HelperAction;
import com.zeahrchelper.InventorySnapshot;
import com.zeahrchelper.RcMode;
import com.zeahrchelper.ReminderService;
import com.zeahrchelper.RotationHelper;
import com.zeahrchelper.RotationStep;
import com.zeahrchelper.StatsScope;
import com.zeahrchelper.ZeahRcHelperConfig;
import com.zeahrchelper.ZeahRcHelperPlugin;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LayoutableRenderableEntity;
import net.runelite.client.ui.overlay.components.LineComponent;

import static net.runelite.client.ui.overlay.OverlayManager.OPTION_CONFIGURE;

public class StatusOverlay extends OverlayPanel
{
	private static final Color LABEL = Color.WHITE;
	private static final Color DETAIL = new Color(170, 170, 170);
	private static final Color WARN = new Color(255, 168, 76);
	private static final Color ESSENCE_OK = new Color(120, 200, 140);
	private static final Dimension SIZE = new Dimension(200, 0);

	private final EssenceAlerts essenceAlerts;
	private final ZeahRcHelperConfig config;
	private final RotationHelper rotationHelper;
	private final ReminderService reminderService;

	@Inject
	private StatusOverlay(
		ZeahRcHelperPlugin plugin,
		ZeahRcHelperConfig config,
		RotationHelper rotationHelper,
		ReminderService reminderService,
		EssenceAlerts essenceAlerts)
	{
		super(plugin);
		setPosition(OverlayPosition.TOP_LEFT);
		this.essenceAlerts = essenceAlerts;
		this.config = config;
		this.rotationHelper = rotationHelper;
		this.reminderService = reminderService;
		panelComponent.setBorder(new Rectangle(8, 8, 8, 8));
		panelComponent.setGap(new Point(0, 4));
		panelComponent.setPreferredSize(SIZE);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OPTION_CONFIGURE, "Jam's Arceuus Runecrafting");
		addMenuEntry(MenuAction.RUNELITE_OVERLAY, "Reset session & totals", "Jam's Arceuus Runecrafting",
			e -> rotationHelper.resetAllCounters());
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showStatusPanel())
		{
			return null;
		}

		HelperAction action = rotationHelper.getCurrentAction();
		boolean inRotation = config.enableHelper()
			&& action != null
			&& action.getStep() != RotationStep.IDLE;
		List<String> warnings = reminderService.getWarnings();
		if (!inRotation && warnings.isEmpty())
		{
			return null;
		}

		RcMode mode = rotationHelper.getResolvedMode();
		InventorySnapshot inv = rotationHelper.getSnapshot();

		panelComponent.getChildren().add(LineComponent.builder()
			.left(mode == RcMode.SOUL ? "Souls" : "Bloods")
			.leftColor(mode.getColor())
			.build());

		List<LayoutableRenderableEntity> rotationLines = new ArrayList<>();
		if (inRotation)
		{
			Color stepColor = action.getColor() != null ? action.getColor() : Color.WHITE;
			rotationLines.add(line("Next", action.getStep().getLabel(), stepColor));
			String detail = action.getDetail();
			if (detail != null && !detail.isEmpty())
			{
				rotationLines.add(LineComponent.builder()
					.left(detail)
					.leftColor(DETAIL)
					.leftFont(FontManager.getRunescapeSmallFont())
					.build());
			}
		}

		LineComponent essenceLine = inv != null && mode == RcMode.BLOOD && config.bloodEssenceReminder()
			? line("Essence", essenceText(inv), essenceColor(inv))
			: null;
		panelComponent.getChildren().addAll(placeEssence(rotationLines, essenceLine, essenceAlerts.isNoActiveEssence()));

		if (inv != null)
		{
			addStatsSection();
		}

		for (String warning : warnings)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left(warning)
				.leftColor(WARN)
				.build());
		}

		return super.render(graphics);
	}

	/**
	 * Orders the lines under the mode header: the Essence line goes first while no essence is
	 * active, so the player sees it before "Next", and after the rotation lines otherwise.
	 *
	 * @param essence the Essence line, or null when it isn't shown
	 */
	static <T> List<T> placeEssence(List<? extends T> rotation, T essence, boolean noActiveEssence)
	{
		List<T> lines = new ArrayList<>(rotation.size() + 1);
		if (essence != null && noActiveEssence)
		{
			lines.add(essence);
		}
		lines.addAll(rotation);
		if (essence != null && !noActiveEssence)
		{
			lines.add(essence);
		}
		return lines;
	}

	private void addStatsSection()
	{
		if (!config.showStats())
		{
			return;
		}

		StatsScope scope = config.statsScope();
		boolean showTrips = config.showTrips();
		boolean showRuneCounts = config.showRuneCounts();
		if (!showTrips && !showRuneCounts)
		{
			return;
		}

		panelComponent.getChildren().add(LineComponent.builder().left("").build());
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Stats (" + scope.panelSuffix() + ")")
			.leftColor(LABEL)
			.build());

		if (showTrips)
		{
			panelComponent.getChildren().add(line(
				"Trips",
				scope.format(rotationHelper.getTripsCompleted(), rotationHelper.getTotalTrips()),
				LABEL));
		}
		if (showRuneCounts)
		{
			if (rotationHelper.getResolvedMode() == RcMode.SOUL)
			{
				panelComponent.getChildren().add(line(
					"Souls",
					scope.format(rotationHelper.getSoulRunesCrafted(), rotationHelper.getTotalSoulRunes()),
					LABEL));
			}
			else
			{
				panelComponent.getChildren().add(line(
					"Bloods",
					scope.format(rotationHelper.getBloodRunesCrafted(), rotationHelper.getTotalBloodRunes()),
					LABEL));
			}
		}
	}

	private static LineComponent line(String left, String right, Color rightColor)
	{
		return LineComponent.builder()
			.left(left)
			.leftColor(LABEL)
			.right(right)
			.rightColor(rightColor)
			.build();
	}

	private String essenceText(InventorySnapshot inv)
	{
		if (inv.isHasActiveBloodEssence())
		{
			Integer charges = reminderService.getBloodEssenceCharges();
			if (charges != null)
			{
				return charges + " charges";
			}
			return "active";
		}
		if (inv.isHasInactiveBloodEssence())
		{
			return "activate";
		}
		return "need one";
	}

	private Color essenceColor(InventorySnapshot inv)
	{
		if (inv.isHasActiveBloodEssence())
		{
			Integer charges = reminderService.getBloodEssenceCharges();
			if (charges != null && charges <= config.bloodEssenceLowCharges())
			{
				return WARN;
			}
			return ESSENCE_OK;
		}
		return WARN;
	}
}
