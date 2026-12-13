package com.zeahrchelper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Notification;
import net.runelite.client.config.Range;

@ConfigGroup(ZeahRcHelperConfig.GROUP)
public interface ZeahRcHelperConfig extends Config
{
	String GROUP = "zeah-rc-helper";
	String PATH_DISPLAY_KEY = "pathDisplay";
	/** Replaced by {@link #PATH_DISPLAY_KEY}; still read once by {@link PathDisplayMigration}. */
	String LEGACY_SHOW_PATH_KEY = "showPath";
	/** Replaced by {@link #PATH_DISPLAY_KEY}; still read once by {@link PathDisplayMigration}. */
	String LEGACY_SHOW_MINIMAP_PATH_KEY = "showMinimapPath";

	@ConfigSection(
		name = "Helper",
		description = "Click-here rotation guidance",
		position = 0
	)
	String helperSection = "helper";

	@ConfigSection(
		name = "Stats",
		description = "Trip and rune counters on the status panel",
		position = 1
	)
	String statsSection = "stats";

	@ConfigSection(
		name = "Reminders",
		description = "Gear, blood essence, and idle warnings",
		position = 2
	)
	String reminderSection = "reminders";

	@ConfigItem(
		keyName = "mode",
		name = "Rune type",
		description = "Which altar to guide. Auto uses soul at 90 Runecraft, otherwise blood.",
		section = helperSection,
		position = 0
	)
	default RcMode mode()
	{
		return RcMode.AUTO;
	}

	@ConfigItem(
		keyName = "enableHelper",
		name = "Enable rotation guidance",
		description = "Show rotation instructions, Routes, click highlights, and the inventory fragment count. Stats and reminders have their own settings.",
		section = helperSection,
		position = 1
	)
	default boolean enableHelper()
	{
		return true;
	}

	@ConfigItem(
		keyName = "highlightNextClick",
		name = "Highlight next click",
		description = "Highlight the next object's clickbox (runestone, shortcut, or altar)",
		section = helperSection,
		position = 2
	)
	default boolean highlightNextClick()
	{
		return true;
	}

	@ConfigItem(
		keyName = PATH_DISPLAY_KEY,
		name = "Path display",
		description = "Where to draw the path to your next destination. Click highlights are unaffected.",
		section = helperSection,
		position = 3
	)
	default PathDisplay pathDisplay()
	{
		return PathDisplay.FLOOR_AND_MINIMAP;
	}

	@ConfigItem(
		keyName = "showStatusPanel",
		name = "Show status panel",
		description = "Show the panel for step guidance, stats, and reminders",
		section = helperSection,
		position = 5
	)
	default boolean showStatusPanel()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showStepGuidance",
		name = "Show step guidance",
		description = "Show the Next row and its instruction on the status panel",
		section = helperSection,
		position = 6
	)
	default boolean showStepGuidance()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showStats",
		name = "Show stats",
		description = "Trip and rune counters as their own section on the status panel",
		section = statsSection,
		position = 0
	)
	default boolean showStats()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showTrips",
		name = "Trips",
		description = "Show finished-run trip counts in the stats section",
		section = statsSection,
		position = 1
	)
	default boolean showTrips()
	{
		return true;
	}

	@ConfigItem(
		keyName = "showRuneCounts",
		name = "Rune counts",
		description = "Show blood or soul craft counts for the current rune type in the stats section",
		section = statsSection,
		position = 2
	)
	default boolean showRuneCounts()
	{
		return true;
	}

	@ConfigItem(
		keyName = "statsScope",
		name = "Stat values",
		description = "Session = this client session. Total = all-time. Session/Total shows both.",
		section = statsSection,
		position = 3
	)
	default StatsScope statsScope()
	{
		return StatsScope.SESSION_AND_TOTAL;
	}

	@ConfigItem(
		keyName = "lanternReminder",
		name = "Gear reminders",
		description = "Remind you to bring a chisel (including jeweller's), a pickaxe, and an abyssal lantern",
		section = reminderSection,
		position = 0
	)
	default boolean lanternReminder()
	{
		return true;
	}

	@ConfigItem(
		keyName = "lanternLogCheck",
		name = "Check lantern logs",
		description = "When gear reminders are on, warn if the lantern is unlit or using logs that don't help this method",
		section = reminderSection,
		position = 1
	)
	default boolean lanternLogCheck()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bloodEssenceReminder",
		name = "Blood essence reminder",
		description = "Show an Essence reminder when it needs attention and outline an inactive blood essence (blood mode only). The notification has its own setting.",
		section = reminderSection,
		position = 2
	)
	default boolean bloodEssenceReminder()
	{
		return true;
	}

	@Range(min = 0, max = 1000)
	@ConfigItem(
		keyName = "bloodEssenceLowCharges",
		name = "Low essence charges",
		description = "Warn when activated blood essence is at or below this many charges. 0 disables low-charge reminders and notifications.",
		section = reminderSection,
		position = 3
	)
	default int bloodEssenceLowCharges()
	{
		return 100;
	}

	@ConfigItem(
		keyName = "bloodEssenceNotification",
		name = "Blood essence notification",
		description = "Notify you when you're crafting blood runes in the area without an active blood essence, and once when it runs low on charges",
		section = reminderSection,
		position = 4
	)
	default Notification bloodEssenceNotification()
	{
		return Notification.ON;
	}

	@ConfigItem(
		keyName = "idleNotification",
		name = "Idle notification",
		description = "Notify you when the game is waiting on your next click, naming the next step",
		section = reminderSection,
		position = 5
	)
	default Notification idleNotification()
	{
		return Notification.ON;
	}

	@Range(min = 3, max = 120)
	@ConfigItem(
		keyName = "idleReminderSeconds",
		name = "Idle delay (seconds)",
		description = "Count you as idle after this long without moving or animating, when no finished step was spotted",
		section = reminderSection,
		position = 6
	)
	default int idleReminderSeconds()
	{
		return 5;
	}

	@ConfigItem(
		keyName = "idleFlash",
		name = "Idle screen tint",
		description = "Gently tint the screen while you're idle, at the same moments as the idle notification. Off by default.",
		section = reminderSection,
		position = 7
	)
	default boolean idleFlash()
	{
		return false;
	}

	@Range(min = 0, max = 600)
	@ConfigItem(
		keyName = "notificationRepeatSeconds",
		name = "Repeat notifications (seconds)",
		description = "Send the idle and blood essence notifications again this often while they still apply. 0 never repeats.",
		section = reminderSection,
		position = 8
	)
	default int notificationRepeatSeconds()
	{
		return 0;
	}
}
