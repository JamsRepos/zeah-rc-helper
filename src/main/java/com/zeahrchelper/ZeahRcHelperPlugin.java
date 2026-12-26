package com.zeahrchelper;

import com.google.inject.Binder;
import com.google.inject.Provides;
import com.zeahrchelper.overlay.EssenceOutlineOverlay;
import com.zeahrchelper.overlay.FragmentStackOverlay;
import com.zeahrchelper.overlay.IdleTintOverlay;
import com.zeahrchelper.overlay.NextClickOverlay;
import com.zeahrchelper.overlay.PathMinimapOverlay;
import com.zeahrchelper.overlay.StatusOverlay;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.GameState;
import net.runelite.api.MenuAction;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.VarbitChanged;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ObjectID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@Slf4j
@PluginDescriptor(
	name = "Jam's Arceuus Runecrafting",
	description = "Click-here helper for Arceuus blood and soul runecrafting, with gear and blood essence reminders",
	tags = {"runecraft", "runecrafting", "blood", "soul", "arceuus", "zeah", "kourend", "skilling"},
	conflicts = {"Easy Arceuus Runecrafting", "easy-arceuus-runecrafting"}
)
public class ZeahRcHelperPlugin extends Plugin
{
	@Inject
	private OverlayManager overlayManager;

	@Inject
	private NextClickOverlay nextClickOverlay;

	@Inject
	private PathMinimapOverlay pathMinimapOverlay;

	@Inject
	private StatusOverlay statusOverlay;

	@Inject
	private FragmentStackOverlay fragmentStackOverlay;

	@Inject
	private IdleTintOverlay idleTintOverlay;

	@Inject
	private EssenceOutlineOverlay essenceOutlineOverlay;

	@Inject
	private RotationHelper rotationHelper;

	@Inject
	private ReminderService reminderService;

	@Inject
	private InventoryChecker inventoryChecker;

	@Inject
	private SceneTracker sceneTracker;

	@Inject
	private PathDisplayMigration pathDisplayMigration;

	@Inject
	private RouteCatalogue routeCatalogue;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ZeahRcHelperConfig config;

	@Inject
	private Notifier notifier;

	@Inject
	private IdleDetector idleDetector;

	@Inject
	private EssenceAlerts essenceAlerts;

	/** Last tick's inventory and tile, for the Idle observation. */
	private InventorySnapshot lastSnapshot;
	private WorldPoint lastTile;
	private boolean lastWorking;
	/** The runestone the player was mining went depleted since the last tick. */
	private boolean runestoneDepleted;

	@Override
	protected void startUp()
	{
		pathDisplayMigration.run();
		routeCatalogue.load();
		rotationHelper.reset();
		// Turned on mid-Trip: no LOGGED_IN event follows, so restore the saved Second Load now.
		clientThread.invoke(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				rotationHelper.onLoggedIn(client.getAccountHash());
			}
		});
		reminderService.reset();
		inventoryChecker.reset();
		sceneTracker.reset();
		sceneTracker.scanScene();
		resetAlerts();
		overlayManager.add(nextClickOverlay);
		overlayManager.add(pathMinimapOverlay);
		overlayManager.add(statusOverlay);
		overlayManager.add(fragmentStackOverlay);
		overlayManager.add(idleTintOverlay);
		overlayManager.add(essenceOutlineOverlay);
		log.debug("Jam's Arceuus Runecrafting started");
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(nextClickOverlay);
		overlayManager.remove(pathMinimapOverlay);
		overlayManager.remove(statusOverlay);
		overlayManager.remove(fragmentStackOverlay);
		overlayManager.remove(idleTintOverlay);
		overlayManager.remove(essenceOutlineOverlay);
		rotationHelper.reset();
		reminderService.reset();
		sceneTracker.reset();
		resetAlerts();
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		rotationHelper.update();
		observeIdle();
		observeEssence();
	}

	/** Runs after the rotation update, so the snapshot and resolved mode are this tick's. */
	private void observeEssence()
	{
		// The snapshot reads an unloaded inventory as empty, which would look like no essence.
		if (client.getItemContainer(InventoryID.INV) == null)
		{
			return;
		}
		InventorySnapshot snapshot = rotationHelper.getSnapshot();
		EssenceAlerts.Outcome outcome = essenceAlerts.observe(EssenceAlerts.Observation.builder()
			.inArea(ZeahRcArea.isInArceuusRc(client))
			.bloodMode(rotationHelper.getResolvedMode() == RcMode.BLOOD)
			.hasActiveEssence(snapshot.isHasActiveBloodEssence())
			.hasInactiveEssence(snapshot.isHasInactiveBloodEssence())
			.charges(reminderService.getBloodEssenceCharges())
			.nowMillis(System.currentTimeMillis())
			.lowChargesThreshold(config.bloodEssenceLowCharges())
			.repeatIntervalMillis(config.notificationRepeatSeconds() * 1000L)
			.build());
		if (outcome.getAlert() != null)
		{
			notifier.notify(config.bloodEssenceNotification(), outcome.getAlert());
		}
	}

	/** Runs after the rotation update, so the step label is the step to do next. */
	private void observeIdle()
	{
		Player player = client.getLocalPlayer();
		WorldPoint tile = player == null ? null : player.getWorldLocation();
		InventorySnapshot snapshot = rotationHelper.getSnapshot();
		RotationStep step = rotationHelper.getCurrentAction().getStep();

		boolean animating = player != null
			&& (player.getAnimation() != -1 || player.getPoseAnimation() != player.getIdlePoseAnimation());
		IdleDetector.Outcome outcome = idleDetector.observe(IdleDetector.Observation.builder()
			.previous(lastSnapshot)
			.current(snapshot)
			.runestoneDepleted(runestoneDepleted)
			.moved(tile != null && lastTile != null && !tile.equals(lastTile))
			.animating(animating)
			.inArea(ZeahRcArea.isInArceuusRc(client))
			.stepLabel(step == RotationStep.IDLE ? null : step.getLabel())
			.nowMillis(System.currentTimeMillis())
			.graceDelayMillis(config.idleReminderSeconds() * 1000L)
			.millisSinceInput((long) Math.min(client.getMouseIdleTicks(), client.getKeyboardIdleTicks())
				* Constants.CLIENT_TICK_LENGTH)
			.repeatIntervalMillis(config.notificationRepeatSeconds() * 1000L)
			.build());

		lastSnapshot = snapshot;
		lastTile = tile;
		// A real animation, not just the walking pose: the player was working something, e.g. mining.
		lastWorking = player != null && player.getAnimation() != -1;
		runestoneDepleted = false;
		if (outcome.getAlert() != null)
		{
			notifier.notify(config.idleNotification(), outcome.getAlert());
		}
	}

	/** Resets the Idle and blood essence alert state together: on start, stop, login screen and hop. */
	private void resetAlerts()
	{
		idleDetector.reset();
		essenceAlerts.reset();
		lastSnapshot = null;
		lastTile = null;
		lastWorking = false;
		runestoneDepleted = false;
	}

	@Subscribe
	public void onMenuOptionClicked(MenuOptionClicked event)
	{
		if (event.getId() != ObjectID.ARCHEUS_ALTAR_BLOOD)
		{
			return;
		}
		MenuAction action = event.getMenuAction();
		if (action == MenuAction.GAME_OBJECT_FIRST_OPTION
			|| action == MenuAction.GAME_OBJECT_SECOND_OPTION
			|| action == MenuAction.GAME_OBJECT_THIRD_OPTION
			|| action == MenuAction.GAME_OBJECT_FOURTH_OPTION
			|| action == MenuAction.GAME_OBJECT_FIFTH_OPTION
			|| action == MenuAction.WIDGET_TARGET_ON_GAME_OBJECT)
		{
			rotationHelper.onBloodAltarClicked();
			rotationHelper.update();
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		sceneTracker.onSpawn(event.getGameObject());
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		sceneTracker.onDespawn(event.getGameObject());
	}

	@Subscribe
	public void onDecorativeObjectSpawned(DecorativeObjectSpawned event)
	{
		sceneTracker.onSpawn(event.getDecorativeObject());
	}

	@Subscribe
	public void onDecorativeObjectDespawned(DecorativeObjectDespawned event)
	{
		sceneTracker.onDespawn(event.getDecorativeObject());
	}

	@Subscribe
	public void onGroundObjectSpawned(GroundObjectSpawned event)
	{
		sceneTracker.onSpawn(event.getGroundObject());
	}

	@Subscribe
	public void onGroundObjectDespawned(GroundObjectDespawned event)
	{
		sceneTracker.onDespawn(event.getGroundObject());
	}

	@Subscribe
	public void onWallObjectSpawned(WallObjectSpawned event)
	{
		sceneTracker.onSpawn(event.getWallObject());
	}

	@Subscribe
	public void onWallObjectDespawned(WallObjectDespawned event)
	{
		sceneTracker.onDespawn(event.getWallObject());
	}

	@Subscribe
	public void onVarbitChanged(VarbitChanged event)
	{
		int id = event.getVarbitId();
		if (id == VarbitID.ARCEUUS_RUNESTONE_1 || id == VarbitID.ARCEUUS_RUNESTONE_2)
		{
			// Only the stone the player was mining: beside it and working on the last tick. lastTile
			// is null until the first tick after login or a hop, so the varbits arriving then
			// don't count as the stone depleting now.
			if (event.getValue() != 0 && lastWorking && lastTile != null
				&& sceneTracker.isBesideRunestone(id, lastTile))
			{
				runestoneDepleted = true;
			}
			rotationHelper.update();
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		if (event.getContainerId() == InventoryID.INV)
		{
			rotationHelper.onInventoryChanged();
		}
	}

	@Subscribe
	public void onChatMessage(ChatMessage event)
	{
		reminderService.onChatMessage(event);
		inventoryChecker.onChatMessage(event);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		if (event.getGameState() == GameState.LOADING)
		{
			sceneTracker.reset();
		}
		else if (event.getGameState() == GameState.HOPPING)
		{
			// No ticks run during a hop, so the Idle timers would be stale on the new world.
			resetAlerts();
			rotationHelper.onWorldHop();
		}
		else if (event.getGameState() == GameState.LOGGED_IN)
		{
			sceneTracker.scanScene();
			rotationHelper.onLoggedIn(client.getAccountHash());
			rotationHelper.reloadSessionTotals();
		}
		else if (event.getGameState() == GameState.LOGIN_SCREEN)
		{
			// Keep the Trip: the relog hint sends the player through here, and a relog can come mid-Trip.
			rotationHelper.onLoggedOut();
			reminderService.reset();
			inventoryChecker.reset();
			sceneTracker.reset();
			resetAlerts();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		// LOGGED_IN may have read the previous profile; ConfigManager can switch to this account's after it.
		clientThread.invoke(rotationHelper::onProfileChanged);
	}

	@Override
	public void configure(Binder binder)
	{
		binder.bind(TripProgress.Store.class).to(ProfileTripStore.class);
	}

	@Provides
	ZeahRcHelperConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(ZeahRcHelperConfig.class);
	}
}
