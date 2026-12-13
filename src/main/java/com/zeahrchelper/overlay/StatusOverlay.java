package com.zeahrchelper.overlay;

import com.zeahrchelper.HelperAction;
import com.zeahrchelper.InventorySnapshot;
import com.zeahrchelper.RcMode;
import com.zeahrchelper.ReminderService;
import com.zeahrchelper.RotationHelper;
import com.zeahrchelper.RotationStep;
import com.zeahrchelper.StatsScope;
import com.zeahrchelper.ZeahRcArea;
import com.zeahrchelper.ZeahRcHelperConfig;
import com.zeahrchelper.ZeahRcHelperPlugin;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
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
	private static final Dimension SIZE = new Dimension(200, 0);
	private static final int PADDING = 8;
	private static final int STAT_COLUMN_GAP = 12;

	private final Client client;
	private final ZeahRcHelperConfig config;
	private final RotationHelper rotationHelper;
	private final ReminderService reminderService;

	@Inject
	private StatusOverlay(
		ZeahRcHelperPlugin plugin,
		Client client,
		ZeahRcHelperConfig config,
		RotationHelper rotationHelper,
		ReminderService reminderService)
	{
		super(plugin);
		setPosition(OverlayPosition.TOP_LEFT);
		this.client = client;
		this.config = config;
		this.rotationHelper = rotationHelper;
		this.reminderService = reminderService;
		panelComponent.setBorder(new Rectangle(PADDING, PADDING, PADDING, PADDING));
		panelComponent.setGap(new Point(0, 4));
		panelComponent.setPreferredSize(SIZE);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OPTION_CONFIGURE, "Jam's Arceuus Runecrafting");
		addMenuEntry(MenuAction.RUNELITE_OVERLAY, "Reset session & totals", "Jam's Arceuus Runecrafting",
			e -> rotationHelper.resetAllCounters());
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showStatusPanel() || client.getGameState() != GameState.LOGGED_IN
			|| !ZeahRcArea.isInArceuusRc(client))
		{
			return null;
		}

		HelperAction action = rotationHelper.getCurrentAction();
		boolean showStep = config.enableHelper() && config.showStepGuidance()
			&& action != null
			&& action.getStep() != RotationStep.IDLE;
		RcMode mode = rotationHelper.getResolvedMode();
		InventorySnapshot inv = rotationHelper.getSnapshot();
		List<String> warnings = inv.isInventoryLoaded() ? reminderService.getWarnings() : List.of();
		LineComponent essence = essenceLine(inv, mode);
		boolean compact = !showStep && essence == null && warnings.isEmpty();
		panelComponent.setPreferredSize(SIZE);

		if (!compact)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left(mode == RcMode.SOUL ? "Souls" : "Bloods")
				.leftColor(mode.getColor())
				.build());
		}

		List<LayoutableRenderableEntity> rotationLines = new ArrayList<>();
		if (showStep)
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

		panelComponent.getChildren().addAll(placeEssence(rotationLines, essence, !inv.isHasActiveBloodEssence()));
		addStatsSection(graphics, mode, compact);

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

	private void addStatsSection(Graphics2D graphics, RcMode mode, boolean compact)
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

		if (!compact)
		{
			panelComponent.getChildren().add(LineComponent.builder().left("").build());
			panelComponent.getChildren().add(LineComponent.builder()
				.left("Stats (" + scope.panelSuffix() + ")")
				.leftColor(LABEL)
				.build());
		}

		FontMetrics metrics = compact ? graphics.getFontMetrics() : null;
		int width = 0;
		if (showTrips)
		{
			width = addStatRow("Trips", scope, rotationHelper.getTripsCompleted(), rotationHelper.getTotalTrips(), metrics);
		}
		if (showRuneCounts)
		{
			if (mode == RcMode.SOUL)
			{
				width = Math.max(width, addStatRow("Souls", scope,
					rotationHelper.getSoulRunesCrafted(), rotationHelper.getTotalSoulRunes(), metrics));
			}
			else
			{
				width = Math.max(width, addStatRow("Bloods", scope,
					rotationHelper.getBloodRunesCrafted(), rotationHelper.getTotalBloodRunes(), metrics));
			}
		}
		if (compact)
		{
			panelComponent.setPreferredSize(new Dimension(width + 2 * PADDING + STAT_COLUMN_GAP, 0));
		}
	}

	private int addStatRow(String label, StatsScope scope, int session, int total, FontMetrics metrics)
	{
		String value = metrics == null ? scope.format(session, total) : scope.formatCompact(session, total);
		panelComponent.getChildren().add(line(label, value, LABEL));
		return metrics == null ? 0 : metrics.stringWidth(label) + metrics.stringWidth(value);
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

	private LineComponent essenceLine(InventorySnapshot inv, RcMode mode)
	{
		if (!inv.isInventoryLoaded() || mode != RcMode.BLOOD || !config.bloodEssenceReminder())
		{
			return null;
		}
		String text = essenceReminderText(inv.isHasActiveBloodEssence(), inv.isHasInactiveBloodEssence(),
			reminderService.getBloodEssenceCharges(), config.bloodEssenceLowCharges());
		return text == null ? null : line("Essence", text, WARN);
	}

	static String essenceReminderText(boolean active, boolean inactive, Integer charges, int lowThreshold)
	{
		if (!active)
		{
			return inactive ? "activate" : "need one";
		}
		return lowThreshold > 0 && charges != null && charges <= lowThreshold ? charges + " charges" : null;
	}
}
