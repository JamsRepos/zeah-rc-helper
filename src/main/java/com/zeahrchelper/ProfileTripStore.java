package com.zeahrchelper;

import javax.annotation.Nullable;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/** Saves the Second-Load-reached flag on the logged-in account's RS profile. */
@Slf4j
final class ProfileTripStore implements TripProgress.Store
{
	static final String KEY_SECOND_LOAD_REACHED = "secondLoadReached";

	private final ConfigManager configManager;

	@Inject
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
			log.debug("Could not read {} from the RS profile; treating it as unset", KEY_SECOND_LOAD_REACHED, ex);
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
		catch (Exception ex)
		{
			log.debug("Could not save {}={} to the RS profile", KEY_SECOND_LOAD_REACHED, value, ex);
		}
	}
}
