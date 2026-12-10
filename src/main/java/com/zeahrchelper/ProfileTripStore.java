package com.zeahrchelper;

import javax.annotation.Nullable;
import net.runelite.client.config.ConfigManager;

/** Saves the Second-Load-reached flag on the logged-in account's RS profile. */
final class ProfileTripStore implements TripProgress.Store
{
	static final String KEY_SECOND_LOAD_REACHED = "secondLoadReached";

	private final ConfigManager configManager;

	ProfileTripStore(ConfigManager configManager)
	{
		this.configManager = configManager;
	}

	@Nullable
	@Override
	public Boolean read()
	{
		try
		{
			return configManager.getRSProfileConfiguration(
				ZeahRcHelperConfig.GROUP, KEY_SECOND_LOAD_REACHED, Boolean.class);
		}
		catch (Exception ex)
		{
			return null;
		}
	}

	@Override
	public void write(boolean value)
	{
		try
		{
			configManager.setRSProfileConfiguration(ZeahRcHelperConfig.GROUP, KEY_SECOND_LOAD_REACHED, value);
		}
		catch (Exception ignored)
		{
		}
	}
}
