package com.zeahrchelper;

import lombok.Getter;

/**
 * The rotation's Agility tiers: each adds one of the Arceuus RC shortcuts. A Leg has one Route per
 * tier. Pass the player's base Agility level, never the boosted one, so a boost wearing off can't
 * leave them at a shortcut they can no longer use.
 */
@Getter
public enum AgilityTier
{
	/** No shortcuts. */
	TIER_1(1, 48),
	/** Adds {@link AgilityShortcut#BOULDER_49}. */
	TIER_2(49, 51),
	/** Adds {@link AgilityShortcut#EAST_52}. */
	TIER_3(52, 68),
	/** Adds {@link AgilityShortcut#NORTH_69}. */
	TIER_4(69, 72),
	/** Adds {@link AgilityShortcut#WEST_73}. */
	TIER_5(73, 99);

	private final int minAgility;
	private final int maxAgility;

	AgilityTier(int minAgility, int maxAgility)
	{
		this.minAgility = minAgility;
		this.maxAgility = maxAgility;
	}

	/** The tier for a base Agility level. Levels below 1 count as tier 1, and above 99 as tier 5. */
	public static AgilityTier of(int baseAgility)
	{
		AgilityTier[] tiers = values();
		for (int i = tiers.length - 1; i > 0; i--)
		{
			if (baseAgility >= tiers[i].minAgility)
			{
				return tiers[i];
			}
		}
		return TIER_1;
	}

	/** Whether a player on this tier has the Agility level for the shortcut. */
	public boolean allows(AgilityShortcut shortcut)
	{
		return shortcut.getMinAgility() <= minAgility;
	}
}
