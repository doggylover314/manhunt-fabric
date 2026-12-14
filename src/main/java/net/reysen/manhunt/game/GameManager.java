package net.reysen.manhunt.game;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.PlayerSpawnFinder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.reysen.manhunt.Manhunt;
import net.reysen.manhunt.Messages;
import net.reysen.manhunt.Perms;
import net.reysen.manhunt.config.SettingsStore;
import net.reysen.manhunt.logic.CompassHolders;
import net.reysen.manhunt.logic.CompassMath;
import net.reysen.manhunt.logic.GameDifficulty;
import net.reysen.manhunt.logic.Goal;
import net.reysen.manhunt.logic.HostTracker;
import net.reysen.manhunt.logic.LocatorRules;
import net.reysen.manhunt.logic.Phase;
import net.reysen.manhunt.logic.Role;
import net.reysen.manhunt.logic.RoleAssigner;
import net.reysen.manhunt.logic.RoleMode;
import net.reysen.manhunt.logic.Seeds;
import net.reysen.manhunt.logic.Settings;
import net.reysen.manhunt.logic.WinRules;
import net.reysen.manhunt.logic.Winner;
import net.reysen.manhunt.world.GameWorlds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * The game state machine: lobby, roles, host, game start, per-second updates, win checks and cleanup.
 * One instance per running server; everything runs on the server thread.
 */
public final class GameManager {
	private static final int SPAWN_LOAD_RADIUS = 3;
	private static final Identifier FREEZE_SPEED = Identifier.fromNamespaceAndPath(Manhunt.MOD_ID, "freeze_speed");
	private static final Identifier FREEZE_JUMP = Identifier.fromNamespaceAndPath(Manhunt.MOD_ID, "freeze_jump");
	private static final float DEFAULT_FLYING_SPEED = 0.05F;

	private static @Nullable GameManager instance;

	private final MinecraftServer server;
	private final SettingsStore store;
	private final Settings settings;
	private final HostTracker hosts = new HostTracker();
	private final Map<UUID, Role> lobbyRoles = new LinkedHashMap<>();
	private final Set<UUID> handPicked = new HashSet<>();
	private final Map<UUID, String> knownNames = new HashMap<>();
	private final Random random = new Random();
	private final Hud hud;
	private final ArrayDeque<Runnable> deferred = new ArrayDeque<>();
	private final Map<UUID, String> pendingDialogs = new HashMap<>();

	private Phase phase = Phase.LOBBY;
	private @Nullable Game game;
	private long tick;
	private int version;
	private boolean restartNoticePending;

	private GameManager(MinecraftServer server) {
		this.server = server;
		this.store = SettingsStore.defaultStore();
		this.settings = store.load();
		this.hud = new Hud(server);
	}

	// ================================================================== lifecycle

	public static void onServerStarted(MinecraftServer server) {
		GameManager manager = new GameManager(server);
		instance = manager;
		manager.restartNoticePending = GameWorlds.deleteStaleGameFolders(server);
		manager.hud.cleanup();
		GameWorlds.openLobby(server);
		Manhunt.LOGGER.info("Manhunt lobby ready in dimension {}", GameWorlds.LOBBY_ID);
	}

	public static void onServerStopping(MinecraftServer server) {
		GameManager manager = instance;
		if (manager == null) {
			return;
		}
		// Cancel a running game cleanly: everyone is saved in the lobby, so they land there on the next join.
		if (manager.game != null) {
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				manager.enterLobby(player);
			}
			manager.hud.hideTimeBar();
			manager.hud.hideProgress();
			manager.hud.hideSidebar();
			manager.hud.clearTeams();
			GameWorlds.markCurrentForDeletion();
			manager.game = null;
		}
		manager.hud.cleanup();
		manager.store.save(manager.settings);
	}

	public static void onServerStopped() {
		instance = null;
		GameWorlds.onServerStopped();
	}

	public static @Nullable GameManager get() {
		return instance;
	}

	// ================================================================== simple accessors

	public Settings settings() {
		return settings;
	}

	public Phase phase() {
		return phase;
	}

	public int version() {
		return version;
	}

	public void changed() {
		version++;
	}

	public void settingsChanged() {
		settings.sanitize();
		store.save(settings);
		version++;
	}

	public MinecraftServer server() {
		return server;
	}

	public boolean isHost(ServerPlayer player) {
		return hosts.isHost(player.getUUID());
	}

	public @Nullable UUID hostId() {
		return hosts.host();
	}

	public String hostName() {
		UUID host = hosts.host();
		return host == null ? "nobody" : knownNames.getOrDefault(host, "?");
	}

	public boolean canEdit(ServerPlayer player) {
		return isHost(player) || Perms.isAdmin(player);
	}

	public Role lobbyRole(UUID id) {
		return lobbyRoles.getOrDefault(id, Role.HUNTER);
	}

	/** Role shown for a player: the game role during a game, the chosen role in the lobby. */
	public Role displayRole(UUID id) {
		if (game != null && game.roles.containsKey(id)) {
			return game.roles.get(id);
		}
		return lobbyRole(id);
	}

	public boolean isHandPicked(UUID id) {
		return handPicked.contains(id);
	}

	public List<ServerPlayer> onlinePlayers() {
		List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
		players.sort(Comparator.comparing(p -> p.getGameProfile().name(), String.CASE_INSENSITIVE_ORDER));
		return players;
	}

	public void defer(Runnable action) {
		deferred.add(action);
	}

	public void expectDialog(ServerPlayer player, String kind) {
		pendingDialogs.put(player.getUUID(), kind);
	}

	/** Consume an expected dialog answer. Returns false for answers we never asked for. */
	public boolean takeDialog(ServerPlayer player, String kind) {
		return kind.equals(pendingDialogs.remove(player.getUUID()));
	}

	// ================================================================== roles and host

	/** Change a lobby role. {@code by} is null when players pick for themselves. */
	public void setLobbyRole(ServerPlayer target, Role role, @Nullable ServerPlayer by) {
		if (phase != Phase.LOBBY) {
			return;
		}
		if (lobbyRole(target.getUUID()) == role) {
			return;
		}
		lobbyRoles.put(target.getUUID(), role);
		if (role != Role.HUNTER) {
			handPicked.remove(target.getUUID());
		}
		syncLobbyTeam(target);
		if (by == null || by == target) {
			target.sendSystemMessage(Messages.rolePicked(role));
		} else {
			target.sendSystemMessage(Messages.roleSetBy(role, by.getGameProfile().name()));
		}
		version++;
	}

	public void toggleHandPicked(ServerPlayer target) {
		UUID id = target.getUUID();
		if (!handPicked.remove(id)) {
			handPicked.add(id);
		}
		version++;
	}

	public void transferHost(ServerPlayer target) {
		UUID old = hosts.host();
		hosts.setHost(target.getUUID());
		if (old != null && old.equals(target.getUUID())) {
			return;
		}
		server.getPlayerList().broadcastSystemMessage(Messages.becameHost(target.getGameProfile().name()), false);
		refreshLobbyItem(old);
		refreshLobbyItem(target.getUUID());
		if (phase == Phase.ENDED) {
			giveSettingsItemToHost();
		}
		version++;
	}

	private void refreshLobbyItem(@Nullable UUID id) {
		if (id == null) return;
		ServerPlayer player = server.getPlayerList().getPlayer(id);
		if (player != null && phase == Phase.LOBBY && GameWorlds.isLobby(player.level())) {
			ManhuntItems.giveLobbyItem(player, canEdit(player));
		}
	}

	private void syncLobbyTeam(ServerPlayer player) {
		if (phase != Phase.LOBBY) return;
		Role role = lobbyRole(player.getUUID());
		if (settings.roleMode == RoleMode.RANDOM && role != Role.SPECTATOR) {
			hud.setTeam(player.getScoreboardName(), null);
		} else {
			hud.setTeam(player.getScoreboardName(), role);
		}
	}

	public void resyncLobbyTeams() {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			syncLobbyTeam(player);
		}
	}

	// ================================================================== join / leave

	public void onJoin(ServerPlayer player) {
		UUID id = player.getUUID();
		knownNames.put(id, player.getGameProfile().name());
		lobbyRoles.putIfAbsent(id, Role.HUNTER);
		boolean becameHost = hosts.onJoin(id, tick);
		hud.addToBars(player);

		switch (phase) {
			case LOBBY, STARTING -> {
				enterLobby(player);
				syncLobbyTeam(player);
				player.sendSystemMessage(Messages.welcome());
				if (restartNoticePending) {
					player.sendSystemMessage(Messages.serverRestartCancelled());
				}
			}
			case HEADSTART, RUNNING, ENDED -> rejoinGame(player);
		}
		if (becameHost) {
			player.sendSystemMessage(Messages.youAreHost());
			refreshLobbyItem(id);
		}
		version++;
	}

	public void onLeave(ServerPlayer player) {
		UUID id = player.getUUID();
		hud.removeFromBars(player);
		pendingDialogs.remove(id);
		Optional<UUID> newHost = hosts.onLeave(id);
		if (newHost.isPresent()) {
			String name = knownNames.getOrDefault(newHost.get(), "?");
			for (ServerPlayer other : server.getPlayerList().getPlayers()) {
				if (other != player) other.sendSystemMessage(Messages.becameHost(name));
			}
			defer(() -> {
				refreshLobbyItem(newHost.get());
				if (phase == Phase.ENDED) giveSettingsItemToHost();
			});
		}
		if (game != null && game.holders.contains(id)) {
			defer(this::rebalanceHolders);
		}
		version++;
	}

	private void rejoinGame(ServerPlayer player) {
		Game g = game;
		if (g == null) return;
		UUID id = player.getUUID();
		g.names.put(id, player.getGameProfile().name());
		Role role = g.roles.get(id);
		if (role == null) {
			g.roles.put(id, Role.SPECTATOR);
			hud.setTeam(player.getScoreboardName(), Role.SPECTATOR);
			sendToGame(player, Role.SPECTATOR);
			player.sendSystemMessage(Messages.joinedAsSpectator());
			return;
		}
		hud.setTeam(player.getScoreboardName(), role);
		if (!g.entered.contains(id) || !GameWorlds.isCurrentGameLevel(player.level())) {
			// Was offline when the game started, or somehow left the game worlds: start fresh at spawn.
			sendToGame(player, role);
		} else {
			player.sendSystemMessage(Messages.rejoined(role));
		}
		if (phase == Phase.HEADSTART && role == Role.HUNTER) {
			freeze(player);
		}
		Game.Waiting waiting = g.waiting.get(id);
		if (waiting != null) {
			beginWaiting(player, waiting);
		}
		if (phase == Phase.ENDED && role != Role.SPECTATOR && player.gameMode() != GameType.SURVIVAL) {
			// Was frozen or waiting to respawn when the game ended while offline.
			unfreeze(player);
			if (player.isSpectator()) {
				finishWaiting(player);
			} else {
				player.setGameMode(GameType.SURVIVAL);
			}
		}
		if (phase == Phase.ENDED && hosts.isHost(id)) {
			giveSettingsItemToHost();
		}
		if (role == Role.HUNTER) {
			rebalanceHolders();
		}
	}

	// ================================================================== lobby state

	/** Teleport to the lobby and reset to the lobby state (adventure, empty inventory, lobby item). */
	public void enterLobby(ServerPlayer player) {
		ServerLevel lobby = GameWorlds.lobby();
		if (lobby == null) return;
		if (player.containerMenu != player.inventoryMenu) {
			player.closeContainer();
		}
		unfreeze(player);
		restoreFlying(player);
		if (player.level() != lobby || player.position().distanceToSqr(GameWorlds.LOBBY_SPAWN) > 400) {
			player.teleport(new TeleportTransition(lobby, GameWorlds.LOBBY_SPAWN, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
		}
		player.setGameMode(GameType.ADVENTURE);
		resetBody(player);
		player.getInventory().clearContent();
		player.setRespawnPosition(null, false);
		ManhuntItems.giveLobbyItem(player, canEdit(player));
	}

	private void resetBody(ServerPlayer player) {
		player.removeAllEffects();
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0F);
		player.setExperienceLevels(0);
		player.setExperiencePoints(0);
		player.setRemainingFireTicks(0);
		player.setAirSupply(player.getMaxAirSupply());
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
	}

	// ================================================================== start

	/** Start a game. Returns an error message or null on success. */
	public @Nullable Component start(String byName, boolean force) {
		if (phase == Phase.ENDED) return Messages.cannotStart(Messages.NOT_IN_LOBBY);
		if (phase != Phase.LOBBY) return Messages.cannotStart(Messages.ALREADY_RUNNING);
		if (GameWorlds.lobby() == null) return Messages.cannotStart(Messages.WORLDS_NOT_READY);

		Map<UUID, Role> chosen = new LinkedHashMap<>();
		for (ServerPlayer player : onlinePlayers()) {
			chosen.put(player.getUUID(), lobbyRole(player.getUUID()));
		}
		Map<UUID, Role> roles = RoleAssigner.assign(chosen, settings.roleMode, settings.randomRunnerCount, random);
		if (!force) {
			switch (RoleAssigner.validate(roles)) {
				case NO_RUNNER -> {
					return Messages.cannotStart(Messages.NEED_RUNNER);
				}
				case NO_HUNTER -> {
					return Messages.cannotStart(Messages.NEED_HUNTER);
				}
				case NONE -> {
				}
			}
		}

		OptionalLong parsed = Seeds.parse(settings.seed);
		long seed = parsed.isPresent() ? parsed.getAsLong() : random.nextLong();
		settings.lastSeed = seed;
		settingsChanged();

		Identifier goalId = Identifier.tryParse(settings.goalItem);
		Item goalItem = goalId == null ? Items.BLAZE_ROD : BuiltInRegistries.ITEM.getOptional(goalId).orElse(Items.BLAZE_ROD);
		if (goalItem == Items.AIR) goalItem = Items.BLAZE_ROD;
		String goalItemName = new ItemStack(goalItem).getHoverName().getString();

		GameWorlds.deleteMarked();
		GameWorlds.GameSet set;
		try {
			set = GameWorlds.createGameSet(server, seed, toVanilla(settings.difficulty));
		} catch (RuntimeException e) {
			Manhunt.LOGGER.error("Could not create the game worlds", e);
			GameWorlds.markCurrentForDeletion();
			return Messages.generationFailed();
		}

		Game g = new Game(set, settings.copy(), goalItem, goalItemName, byName, tick);
		for (Map.Entry<UUID, Role> entry : roles.entrySet()) {
			g.roles.put(entry.getKey(), entry.getValue());
			g.names.put(entry.getKey(), knownNames.getOrDefault(entry.getKey(), "?"));
		}
		game = g;
		phase = Phase.STARTING;
		restartNoticePending = false;
		version++;

		ServerChunkCache chunks = set.overworld.getChunkSource();
		ChunkPos origin = chunks.getGenerator().getOrigin(chunks.randomState());
		g.spawnChunk = origin;
		g.spawnLoad = chunks.addTicketAndLoadWithRadius(TicketType.PLAYER_SPAWN, origin, SPAWN_LOAD_RADIUS);

		hud.showProgress(server.getPlayerList().getPlayers());
		server.getPlayerList().broadcastSystemMessage(Messages.gameStarting(byName), false);
		Manhunt.LOGGER.info("Manhunt game starting (seed {}, started by {})", seed, byName);
		return null;
	}

	private static Difficulty toVanilla(GameDifficulty difficulty) {
		return switch (difficulty) {
			case PEACEFUL -> Difficulty.PEACEFUL;
			case EASY -> Difficulty.EASY;
			case NORMAL -> Difficulty.NORMAL;
			case HARD -> Difficulty.HARD;
		};
	}

	private void tickStarting(Game g) {
		if (g.spawnLoad == null || g.spawnChunk == null) return;
		if (tick % 10 == 0) {
			hud.setProgress(loadedPercent(g.worlds.overworld, g.spawnChunk));
		}
		if (!g.spawnLoad.isDone()) return;
		if (g.spawnLoad.isCompletedExceptionally()) {
			Manhunt.LOGGER.error("Loading the game spawn area failed");
			server.getPlayerList().broadcastSystemMessage(Messages.generationFailed(), false);
			cancelStarting();
			return;
		}
		g.spawnLoad = null;
		finishStart(g);
	}

	private static int loadedPercent(ServerLevel level, ChunkPos center) {
		int total = 0;
		int loaded = 0;
		ServerChunkCache chunks = level.getChunkSource();
		for (int dx = -SPAWN_LOAD_RADIUS; dx <= SPAWN_LOAD_RADIUS; dx++) {
			for (int dz = -SPAWN_LOAD_RADIUS; dz <= SPAWN_LOAD_RADIUS; dz++) {
				total++;
				if (chunks.getChunkNow(center.x() + dx, center.z() + dz) != null) loaded++;
			}
		}
		return loaded * 100 / total;
	}

	private void cancelStarting() {
		hud.hideProgress();
		GameWorlds.markCurrentForDeletion();
		game = null;
		phase = Phase.LOBBY;
		version++;
	}

	private void finishStart(Game g) {
		hud.setProgress(100);
		hud.hideProgress();
		g.worlds.spawn = findSpawn(g.worlds.overworld, g.spawnChunk);
		Manhunt.LOGGER.info("Manhunt game spawn at {}", g.worlds.spawn.toShortString());

		// Players who joined while the world was generating take part as spectators.
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!g.roles.containsKey(player.getUUID())) {
				g.roles.put(player.getUUID(), Role.SPECTATOR);
				g.names.put(player.getUUID(), player.getGameProfile().name());
			}
		}
		for (Map.Entry<UUID, Role> entry : g.roles.entrySet()) {
			if (entry.getValue() == Role.RUNNER) {
				g.lives.put(entry.getKey(), g.settings.runnerLives);
				g.runnerIds.add(entry.getKey());
			}
		}
		g.headStartLeft = g.settings.headStartSeconds;
		phase = g.headStartLeft > 0 ? Phase.HEADSTART : Phase.RUNNING;

		hud.clearTeams();
		hud.showSidebar();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Role role = g.roles.get(player.getUUID());
			hud.setTeam(player.getScoreboardName(), role);
			sendToGame(player, role);
		}
		if (g.settings.goal == Goal.SURVIVE) {
			hud.showTimeBar(server.getPlayerList().getPlayers());
			hud.setTimeLeft(g.settings.timeLimitMinutes * 60L, g.settings.timeLimitMinutes * 60L);
		}
		selectHolders(g);
		broadcastSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F);
		server.getPlayerList().broadcastSystemMessage(Messages.seedInfo(g.worlds.seed), false);
		if (phase == Phase.HEADSTART) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Role role = g.roles.get(player.getUUID());
				Component headline = switch (role == null ? Role.SPECTATOR : role) {
					case HUNTER -> Messages.headStartTitleHunter();
					case RUNNER -> Messages.headStartTitleRunner();
					case SPECTATOR -> Messages.headStartTitleSpectator();
				};
				title(player, headline, Messages.headStartSubtitle(g.headStartLeft));
			}
		} else {
			release(g);
		}
		updateSidebar(g);
		version++;
	}

	private static BlockPos findSpawn(ServerLevel level, @Nullable ChunkPos center) {
		ChunkPos origin = center != null ? center : new ChunkPos(0, 0);
		// Same spiral as vanilla's initial spawn search, limited to the chunks we loaded.
		int x = 0;
		int z = 0;
		int dx = 0;
		int dz = -1;
		int side = SPAWN_LOAD_RADIUS * 2 + 1;
		for (int i = 0; i < side * side; i++) {
			if (Math.abs(x) <= SPAWN_LOAD_RADIUS && Math.abs(z) <= SPAWN_LOAD_RADIUS) {
				BlockPos found = PlayerSpawnFinder.getSpawnPosInChunk(level, new ChunkPos(origin.x() + x, origin.z() + z));
				if (found != null) {
					return found;
				}
			}
			if (x == z || x < 0 && x == -z || x > 0 && x == 1 - z) {
				int old = dx;
				dx = -dz;
				dz = old;
			}
			x += dx;
			z += dz;
		}
		BlockPos corner = origin.getWorldPosition();
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, corner.getX() + 8, corner.getZ() + 8);
		return new BlockPos(corner.getX() + 8, Math.max(y, level.getSeaLevel()) + 1, corner.getZ() + 8);
	}

	/** Teleport a participant to the game spawn and reset them for a fresh game. */
	private void sendToGame(ServerPlayer player, @Nullable Role role) {
		Game g = game;
		if (g == null || role == null) return;
		if (player.containerMenu != player.inventoryMenu) {
			player.closeContainer();
		}
		BlockPos spawn = GameWorlds.spawnOf(g.worlds);
		Vec3 pos = Vec3.atBottomCenterOf(spawn);
		player.stopRiding();
		player.teleport(new TeleportTransition(g.worlds.overworld, pos, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
		unfreeze(player);
		restoreFlying(player);
		resetBody(player);
		player.getInventory().clearContent();
		player.getEnderChestInventory().clearContent();
		player.setRespawnPosition(null, false);
		revokeAdvancements(player);
		g.entered.add(player.getUUID());
		switch (role) {
			case RUNNER -> player.setGameMode(GameType.SURVIVAL);
			case HUNTER -> {
				if (phase == Phase.HEADSTART) {
					player.setGameMode(GameType.ADVENTURE);
					freeze(player);
				} else {
					player.setGameMode(GameType.SURVIVAL);
				}
			}
			case SPECTATOR -> player.setGameMode(GameType.SPECTATOR);
		}
	}

	private void revokeAdvancements(ServerPlayer player) {
		PlayerAdvancements advancements = player.getAdvancements();
		for (AdvancementHolder holder : server.getAdvancements().getAllAdvancements()) {
			AdvancementProgress progress = advancements.getOrStartProgress(holder);
			if (!progress.hasProgress()) continue;
			List<String> done = new ArrayList<>();
			for (String criterion : progress.getCompletedCriteria()) {
				done.add(criterion);
			}
			for (String criterion : done) {
				advancements.revoke(holder, criterion);
			}
		}
	}

	// ================================================================== freezing and respawn waiting

	private void freeze(ServerPlayer player) {
		Game g = game;
		if (g != null) {
			g.frozenAt.put(player.getUUID(), player.position());
		}
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			speed.addOrUpdateTransientModifier(new AttributeModifier(FREEZE_SPEED, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
		AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null) {
			jump.addOrUpdateTransientModifier(new AttributeModifier(FREEZE_JUMP, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private void unfreeze(ServerPlayer player) {
		if (game != null) {
			game.frozenAt.remove(player.getUUID());
		}
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) speed.removeModifier(FREEZE_SPEED);
		AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
		if (jump != null) jump.removeModifier(FREEZE_JUMP);
	}

	private static void restoreFlying(ServerPlayer player) {
		if (player.getAbilities().getFlyingSpeed() != DEFAULT_FLYING_SPEED) {
			player.getAbilities().setFlyingSpeed(DEFAULT_FLYING_SPEED);
			player.onUpdateAbilities();
		}
	}

	public boolean isFrozen(ServerPlayer player) {
		return game != null && phase == Phase.HEADSTART && game.frozenAt.containsKey(player.getUUID());
	}

	public boolean isWaitingRespawn(ServerPlayer player) {
		return game != null && game.waiting.containsKey(player.getUUID());
	}

	/** Called right after a waiting hunter respawned (or rejoined): spectator, blind, locked in place. */
	private void beginWaiting(ServerPlayer player, Game.Waiting waiting) {
		long ticksLeft = waiting.untilTick() - tick;
		if (ticksLeft <= 0) {
			finishWaiting(player);
			return;
		}
		player.setGameMode(GameType.SPECTATOR);
		player.getAbilities().setFlyingSpeed(0.0F);
		player.onUpdateAbilities();
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, (int) ticksLeft + 40, 0, false, false, false));
		int seconds = (int) ((ticksLeft + 19) / 20);
		title(player, Messages.respawnTitle(), Messages.respawnSubtitle(seconds));
	}

	private void finishWaiting(ServerPlayer player) {
		Game g = game;
		if (g == null) return;
		g.waiting.remove(player.getUUID());
		player.removeEffect(MobEffects.BLINDNESS);
		restoreFlying(player);
		if (player.getCamera() != player) {
			player.setCamera(player);
		}
		TeleportTransition target = player.findRespawnPositionAndUseSpawnBlock(true, TeleportTransition.DO_NOTHING);
		if (target.missingRespawnBlock()) {
			player.setRespawnPosition(null, false);
			player.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.NO_RESPAWN_BLOCK_AVAILABLE, 0.0F));
		}
		player.setGameMode(GameType.SURVIVAL);
		player.teleport(target);
		resetBody(player);
		clearTitle(player);
		ensureCompass(player);
	}

	/**
	 * Respawn position override for waiting hunters (they reappear at their death spot).
	 * Returns null for vanilla handling.
	 */
	public @Nullable TeleportTransition waitingRespawnTarget(ServerPlayer player) {
		Game g = game;
		if (g == null) return null;
		Game.Waiting waiting = g.waiting.get(player.getUUID());
		if (waiting == null || !GameWorlds.isCurrentGameLevel(waiting.level())) return null;
		if (waiting.untilTick() <= tick) {
			// Waited long enough on the death screen: respawn normally.
			g.waiting.remove(player.getUUID());
			return null;
		}
		return new TeleportTransition(waiting.level(), waiting.pos(), Vec3.ZERO, waiting.yRot(), waiting.xRot(), TeleportTransition.DO_NOTHING);
	}

	/**
	 * Default respawn (no bed or anchor) for game participants: the game overworld spawn instead of the lobby.
	 * Returns null for vanilla handling.
	 */
	public @Nullable TeleportTransition defaultRespawnTarget(ServerPlayer player, boolean missingRespawnBlock,
			TeleportTransition.PostTeleportTransition post) {
		Game g = game;
		if (g == null || phase == Phase.STARTING || !g.roles.containsKey(player.getUUID())) return null;
		ServerLevel level = g.worlds.overworld;
		BlockPos spawn = GameWorlds.spawnOf(g.worlds);
		Vec3 pos = Vec3.atBottomCenterOf(player.adjustSpawnLocation(level, spawn));
		return new TeleportTransition(level, pos, Vec3.ZERO, 0.0F, 0.0F, missingRespawnBlock, false, Set.of(), post);
	}

	// ================================================================== keep inventory for runners

	/** Asked by the keep-inventory mixins while a runner's death drops are computed. */
	public boolean keepInventoryOnDeath(Player player) {
		Game g = game;
		if (g == null || !(phase == Phase.HEADSTART || phase == Phase.RUNNING)) return false;
		if (!g.settings.runnerKeepInventory || !g.isRunner(player.getUUID())) return false;
		g.keptInventory.add(player.getUUID());
		return true;
	}

	/** Asked when the respawned player is created: copy the inventory if it was kept at death. */
	public boolean restoreKeptInventory(Player newPlayer) {
		Game g = game;
		return g != null && g.keptInventory.remove(newPlayer.getUUID());
	}

	// ================================================================== events

	public void onDeath(LivingEntity entity, DamageSource source) {
		Game g = game;
		if (g == null) return;
		if (entity instanceof EnderDragon && GameWorlds.isGameEnd(entity.level()) && GameWorlds.isCurrentGameLevel(entity.level())) {
			if (phase == Phase.HEADSTART || phase == Phase.RUNNING) {
				Entity killer = source.getEntity();
				String by = killer instanceof ServerPlayer p ? p.getGameProfile().name() : null;
				checkWin(WinRules.Event.DRAGON_KILLED, Messages.reasonDragon(by));
			}
			return;
		}
		if (!(entity instanceof ServerPlayer player)) return;
		if (!(phase == Phase.HEADSTART || phase == Phase.RUNNING)) return;
		UUID id = player.getUUID();
		Role role = g.roles.get(id);
		if (role == Role.RUNNER) {
			g.runnerDeaths++;
			int left = WinRules.livesAfterDeath(g.lives.getOrDefault(id, 1));
			g.lives.put(id, left);
			String name = player.getGameProfile().name();
			if (left <= 0) {
				LivingEntity credit = player.getKillCredit();
				String killer = credit instanceof ServerPlayer p ? p.getGameProfile().name() : null;
				server.getPlayerList().broadcastSystemMessage(Messages.runnerOutOfLives(name), false);
				checkWin(WinRules.Event.RUNNER_OUT_OF_LIVES, Messages.reasonOutOfLives(name, killer));
			} else {
				server.getPlayerList().broadcastSystemMessage(Messages.runnerDied(name, left), false);
			}
			updateSidebar(g);
		} else if (role == Role.HUNTER) {
			g.hunterDeaths++;
			g.sentTargets.remove(id);
			int seconds = g.settings.hunterRespawnSeconds;
			if (seconds > 0 && GameWorlds.isCurrentGameLevel(player.level())) {
				g.waiting.put(id, new Game.Waiting((ServerLevel) player.level(), player.position(), player.getYRot(), player.getXRot(),
					tick + seconds * 20L));
			}
		}
	}

	public void onRespawn(ServerPlayer newPlayer) {
		Game g = game;
		if (g == null) return;
		Game.Waiting waiting = g.waiting.get(newPlayer.getUUID());
		if (waiting != null) {
			beginWaiting(newPlayer, waiting);
			return;
		}
		if (g.isHunter(newPlayer.getUUID()) && (phase == Phase.HEADSTART || phase == Phase.RUNNING)) {
			ensureCompass(newPlayer);
		}
		if (phase == Phase.ENDED && hosts.isHost(newPlayer.getUUID())) {
			giveSettingsItemToHost();
		}
	}

	public void onChangeLevel(ServerPlayer player, ServerLevel destination) {
		Game g = game;
		if (g == null || phase != Phase.RUNNING && phase != Phase.HEADSTART) return;
		if (g.isRunner(player.getUUID()) && destination == g.worlds.end) {
			checkWin(WinRules.Event.RUNNER_ENTERED_END, Messages.reasonEnteredEnd(player.getGameProfile().name()));
		}
		g.sentTargets.clear();
	}

	/** Damage filter: no damage in the lobby, frozen hunters are invulnerable. */
	public boolean allowDamage(LivingEntity entity) {
		if (!(entity instanceof ServerPlayer player)) return true;
		if (GameWorlds.isLobby(player.level())) return false;
		return !isFrozen(player);
	}

	/** Locator bar filter, asked by the waypoint mixins. Only active while a game is being played. */
	public boolean hidesWaypoint(LivingEntity source, ServerPlayer receiver) {
		Game g = game;
		if (g == null || !(phase == Phase.HEADSTART || phase == Phase.RUNNING) || !(source instanceof ServerPlayer)) {
			return false;
		}
		return LocatorRules.hides(g.roles.get(source.getUUID()), g.roles.get(receiver.getUUID()));
	}

	/** Interaction filter shared by all use/attack callbacks. */
	public boolean blocksInteraction(Player player) {
		if (!(player instanceof ServerPlayer sp)) return false;
		return isFrozen(sp) || isWaitingRespawn(sp);
	}

	/** Right-click with the tracking compass: switch to the next online runner. */
	public InteractionResult cycleCompass(ServerPlayer player) {
		Game g = game;
		if (g == null || !(phase == Phase.HEADSTART || phase == Phase.RUNNING)) return InteractionResult.FAIL;
		List<UUID> runners = onlineRunners(g);
		UUID next = CompassMath.nextTarget(runners, g.targets.get(player.getUUID()));
		if (next == null) {
			player.connection.send(new ClientboundSetActionBarTextPacket(Messages.noRunnerToTrack()));
			return InteractionResult.FAIL;
		}
		g.targets.put(player.getUUID(), next);
		g.sentTargets.remove(player.getUUID());
		updateCompass(g, player, true);
		player.connection.send(new ClientboundSetActionBarTextPacket(Messages.trackingActionBar(g.name(next))));
		playSound(player, SoundEvents.UI_BUTTON_CLICK, 1.2F);
		return InteractionResult.SUCCESS;
	}

	// ================================================================== tick

	public void tick() {
		tick++;
		while (!deferred.isEmpty()) {
			deferred.poll().run();
		}
		Game g = game;
		switch (phase) {
			case LOBBY -> tickLobby();
			case STARTING -> {
				tickLobby();
				if (g != null) tickStarting(g);
			}
			case HEADSTART, RUNNING -> {
				if (g != null) tickGame(g);
			}
			case ENDED -> {
			}
		}
		if (tick % 20 == 0) {
			if (g != null && (phase == Phase.HEADSTART || phase == Phase.RUNNING)) {
				secondGame(g);
			}
			if (phase == Phase.LOBBY || phase == Phase.STARTING) {
				secondLobby();
			}
		}
	}

	private void tickLobby() {
		ServerLevel lobby = GameWorlds.lobby();
		if (lobby == null) return;
		List<ServerPlayer> players = lobby.players();
		for (int i = 0; i < players.size(); i++) {
			ServerPlayer player = players.get(i);
			if (player.getY() < GameWorlds.LOBBY_VOID_Y) {
				player.teleport(new TeleportTransition(lobby, GameWorlds.LOBBY_SPAWN, Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING));
				player.resetFallDistance();
			}
		}
	}

	private void secondLobby() {
		ServerLevel lobby = GameWorlds.lobby();
		if (lobby == null) return;
		for (ServerPlayer player : lobby.players()) {
			if (player.isCreative() || player.isSpectator()) continue;
			boolean shouldHaveSettings = canEdit(player);
			ItemStack held = player.getInventory().getItem(ManhuntItems.LOBBY_SLOT);
			boolean ok = shouldHaveSettings ? ManhuntItems.isSettingsItem(held) : ManhuntItems.isPickerItem(held);
			if (!ok || !player.getOffhandItem().isEmpty()) {
				player.getInventory().clearContent();
				ManhuntItems.giveLobbyItem(player, shouldHaveSettings);
			}
		}
	}

	private void tickGame(Game g) {
		// Keep frozen hunters in place (the movement attributes already stop the client, this catches pushes).
		if (phase == Phase.HEADSTART && !g.frozenAt.isEmpty()) {
			for (Map.Entry<UUID, Vec3> entry : g.frozenAt.entrySet()) {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player != null && player.position().distanceToSqr(entry.getValue()) > 0.04) {
					Vec3 at = entry.getValue();
					player.connection.teleport(at.x, at.y, at.z, player.getYRot(), player.getXRot());
				}
			}
		}
		// Dead hunters stay at their death spot.
		if (!g.waiting.isEmpty()) {
			for (Map.Entry<UUID, Game.Waiting> entry : g.waiting.entrySet()) {
				ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
				if (player == null || player.isDeadOrDying()) continue;
				Game.Waiting w = entry.getValue();
				if (player.getCamera() != player) {
					player.setCamera(player);
				}
				if (player.level() != w.level()) {
					player.teleport(new TeleportTransition(w.level(), w.pos(), Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
				} else if (player.position().distanceToSqr(w.pos()) > 0.04) {
					player.connection.teleport(w.pos().x, w.pos().y, w.pos().z, player.getYRot(), player.getXRot());
				}
			}
		}
		// Goal item: checked every tick so no way of getting it is missed.
		if (phase == Phase.RUNNING && g.settings.goal == Goal.OBTAIN_ITEM) {
			for (int i = 0; i < g.runnerIds.size(); i++) {
				ServerPlayer player = server.getPlayerList().getPlayer(g.runnerIds.get(i));
				if (player != null && hasItem(player, g.goalItem)) {
					checkWin(WinRules.Event.GOAL_ITEM_OBTAINED, Messages.reasonItem(player.getGameProfile().name(), g.goalItemName));
					return;
				}
			}
		}
	}

	private static boolean hasItem(ServerPlayer player, Item item) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).is(item)) return true;
		}
		return player.containerMenu.getCarried().is(item);
	}

	private void secondGame(Game g) {
		g.elapsedSeconds++;
		if (phase == Phase.HEADSTART) {
			g.headStartLeft--;
			if (g.headStartLeft <= 0) {
				release(g);
			} else {
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (!g.roles.containsKey(player.getUUID()) || g.waiting.containsKey(player.getUUID())) continue;
					if (g.headStartLeft <= 5) {
						title(player, Messages.countdownNumber(g.headStartLeft), Component.empty());
						playSound(player, SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F);
					}
					player.connection.send(new ClientboundSetActionBarTextPacket(
						g.isHunter(player.getUUID()) ? Messages.frozenActionBar() : Messages.headStartActionBar(g.headStartLeft)));
				}
			}
		} else {
			g.runningSeconds++;
			if (g.settings.goal == Goal.SURVIVE) {
				long total = g.settings.timeLimitMinutes * 60L;
				hud.setTimeLeft(total - g.runningSeconds, total);
				if (WinRules.timeLimitReached(g.runningSeconds, g.settings.timeLimitMinutes)) {
					checkWin(WinRules.Event.TIME_LIMIT_REACHED, Messages.reasonSurvived());
					if (game == null || phase != Phase.RUNNING) return;
				}
			}
			if (g.settings.glowEnabled && WinRules.glowStartsAt(g.runningSeconds, g.settings.glowIntervalMinutes)) {
				pulseGlow(g);
			}
		}
		if (phase != Phase.HEADSTART && phase != Phase.RUNNING) return;

		// Runners offline for too long.
		if (onlineRunners(g).isEmpty()) {
			g.runnersOfflineSeconds++;
			if (WinRules.runnersOfflineTooLong(g.runnersOfflineSeconds)) {
				checkWin(WinRules.Event.RUNNERS_OFFLINE_TOO_LONG, Messages.reasonOffline());
				return;
			}
			if (g.runnersOfflineSeconds == 1 || g.runnersOfflineSeconds % 60 == 0) {
				server.getPlayerList().broadcastSystemMessage(
					Messages.runnersOfflineWarning(WinRules.RUNNERS_OFFLINE_LIMIT_SECONDS - g.runnersOfflineSeconds), false);
			}
		} else {
			g.runnersOfflineSeconds = 0;
		}

		// A runner already standing in the game End (also covers cases the level change event misses).
		if (g.settings.goal == Goal.ENTER_END) {
			for (ServerPlayer player : g.worlds.end.players()) {
				if (g.isRunner(player.getUUID())) {
					checkWin(WinRules.Event.RUNNER_ENTERED_END, Messages.reasonEnteredEnd(player.getGameProfile().name()));
					return;
				}
			}
		}

		// Respawn countdowns.
		if (!g.waiting.isEmpty()) {
			for (UUID id : List.copyOf(g.waiting.keySet())) {
				ServerPlayer player = server.getPlayerList().getPlayer(id);
				if (player == null || player.isDeadOrDying()) continue;
				long ticksLeft = g.waiting.get(id).untilTick() - tick;
				if (ticksLeft <= 0) {
					finishWaiting(player);
				} else {
					title(player, Messages.respawnTitle(), Messages.respawnSubtitle((int) ((ticksLeft + 19) / 20)));
				}
			}
		}

		updateCompasses(g);
		updateSidebar(g);
	}

	private void release(Game g) {
		phase = Phase.RUNNING;
		for (UUID id : List.copyOf(g.frozenAt.keySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				unfreeze(player);
				if (!g.waiting.containsKey(id)) player.setGameMode(GameType.SURVIVAL);
			}
		}
		g.frozenAt.clear();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (g.isHunter(player.getUUID()) && player.gameMode() == GameType.ADVENTURE) {
				player.setGameMode(GameType.SURVIVAL);
			}
			if (g.roles.containsKey(player.getUUID())) {
				title(player, Messages.huntersReleasedTitle(), Component.empty());
			}
		}
		server.getPlayerList().broadcastSystemMessage(Messages.huntersReleasedChat(), false);
		broadcastSound(SoundEvents.RAID_HORN.value(), 1.0F);
		version++;
	}

	private void pulseGlow(Game g) {
		int duration = g.settings.glowDurationSeconds * 20;
		for (UUID id : onlineRunners(g)) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				player.addEffect(new MobEffectInstance(MobEffects.GLOWING, duration, 0, false, false, true));
			}
		}
		server.getPlayerList().broadcastSystemMessage(Messages.runnersRevealed(), false);
		broadcastSound(SoundEvents.BEACON_ACTIVATE, 1.4F);
	}

	private List<UUID> onlineRunners(Game g) {
		List<UUID> result = new ArrayList<>();
		for (Map.Entry<UUID, Role> entry : g.roles.entrySet()) {
			if (entry.getValue() == Role.RUNNER && server.getPlayerList().getPlayer(entry.getKey()) != null) {
				result.add(entry.getKey());
			}
		}
		return result;
	}

	// ================================================================== compass

	private void selectHolders(Game g) {
		g.holders.clear();
		if (!g.settings.compassEnabled) return;
		List<UUID> hunters = onlineHunters(g);
		g.holders = new java.util.LinkedHashSet<>(CompassHolders.select(hunters, g.settings.compassHolders, handPicked,
			g.settings.compassHandPicked, random));
		for (UUID id : g.holders) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) ensureCompass(player);
		}
	}

	private List<UUID> onlineHunters(Game g) {
		List<UUID> result = new ArrayList<>();
		for (Map.Entry<UUID, Role> entry : g.roles.entrySet()) {
			if (entry.getValue() == Role.HUNTER && server.getPlayerList().getPlayer(entry.getKey()) != null) {
				result.add(entry.getKey());
			}
		}
		return result;
	}

	private void rebalanceHolders() {
		Game g = game;
		if (g == null || !g.settings.compassEnabled || !(phase == Phase.HEADSTART || phase == Phase.RUNNING)) return;
		g.holders = new java.util.LinkedHashSet<>(CompassHolders.rebalance(g.holders, onlineHunters(g), g.settings.compassHolders, random));
		for (UUID id : g.holders) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) ensureCompass(player);
		}
		version++;
	}

	private void ensureCompass(ServerPlayer player) {
		Game g = game;
		if (g == null || !g.holders.contains(player.getUUID())) return;
		if (player.isSpectator() || player.isDeadOrDying() || g.waiting.containsKey(player.getUUID())) return;
		Inventory inventory = player.getInventory();
		if (ManhuntItems.findCompass(inventory) >= 0) return;
		ItemStack compass = ManhuntItems.compass(null, Optional.empty());
		if (!inventory.add(compass) && player.getOffhandItem().isEmpty()) {
			player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, compass);
		}
		g.sentTargets.remove(player.getUUID());
		updateCompass(g, player, true);
	}

	private void updateCompasses(Game g) {
		for (UUID id : g.holders) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player == null) continue;
			ensureCompass(player);
			updateCompass(g, player, false);
		}
		// Compasses on players who are no longer holders are taken away.
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (!g.holders.contains(player.getUUID()) && ManhuntItems.findCompass(player.getInventory()) >= 0) {
				ManhuntItems.removeCompasses(player.getInventory());
			}
		}
	}

	private void updateCompass(Game g, ServerPlayer holder, boolean force) {
		int slot = ManhuntItems.findCompass(holder.getInventory());
		if (slot < 0) return;
		ItemStack stack = holder.getInventory().getItem(slot);
		UUID targetId = g.targets.get(holder.getUUID());
		ServerPlayer target = targetId == null ? null : server.getPlayerList().getPlayer(targetId);
		if (target == null || !g.isRunner(targetId)) {
			List<UUID> runners = onlineRunners(g);
			targetId = runners.isEmpty() ? null : runners.get(0);
			target = targetId == null ? null : server.getPlayerList().getPlayer(targetId);
			if (targetId != null) {
				g.targets.put(holder.getUUID(), targetId);
				force = true;
			}
		}
		GlobalPos newPos = target != null && target.level() == holder.level()
			? GlobalPos.of(target.level().dimension(), target.blockPosition()) : null;
		GlobalPos oldPos = g.sentTargets.get(holder.getUUID());
		boolean update = force;
		if (!update) {
			double movedSq = 0;
			double distanceSq = 0;
			if (newPos != null && oldPos != null && newPos.dimension() == oldPos.dimension()) {
				movedSq = horizontalDistSq(newPos.pos(), oldPos.pos());
				distanceSq = horizontalDistSq(newPos.pos(), holder.blockPosition());
			} else if (newPos != null && oldPos != null) {
				movedSq = Double.MAX_VALUE;
			}
			update = CompassMath.needsUpdate(oldPos != null, newPos != null, movedSq, distanceSq);
		}
		if (!update) return;
		stack.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.ofNullable(newPos), false));
		String name = targetId == null ? null : g.name(targetId);
		ManhuntItems.setCompassLore(stack, name);
		if (newPos == null) {
			g.sentTargets.remove(holder.getUUID());
		} else {
			g.sentTargets.put(holder.getUUID(), newPos);
		}
	}

	private static double horizontalDistSq(BlockPos a, BlockPos b) {
		double dx = a.getX() - b.getX();
		double dz = a.getZ() - b.getZ();
		return dx * dx + dz * dz;
	}

	// ================================================================== sidebar

	private void updateSidebar(Game g) {
		List<Component> lines = new ArrayList<>(15);
		if (phase == Phase.HEADSTART) {
			lines.add(Messages.sidebarHeadStart(g.headStartLeft));
		} else {
			lines.add(Messages.sidebarTime(phase == Phase.ENDED ? g.endedAtSeconds : g.runningSeconds));
		}
		lines.add(Messages.sidebarGoal(Messages.goalShort(g.settings.goal, g.goalItemName, g.settings.timeLimitMinutes)));
		lines.add(Component.literal(" "));
		lines.add(Messages.sidebarRunnersHeader());
		int shown = 0;
		int runners = 0;
		int runnersLeft = 0;
		int huntersLeft = 0;
		for (Map.Entry<UUID, Role> entry : g.roles.entrySet()) {
			boolean online = server.getPlayerList().getPlayer(entry.getKey()) != null;
			if (entry.getValue() == Role.HUNTER && online) huntersLeft++;
			if (entry.getValue() != Role.RUNNER) continue;
			runners++;
			int lives = g.lives.getOrDefault(entry.getKey(), 0);
			if (lives > 0 && online) runnersLeft++;
			if (shown < 8) {
				lines.add(Messages.sidebarRunner(g.name(entry.getKey()), lives, online));
				shown++;
			}
		}
		if (runners > shown) {
			lines.add(Messages.sidebarMore(runners - shown));
		}
		lines.add(Component.literal("  "));
		if (phase == Phase.ENDED) {
			lines.add(g.winner != null ? Messages.sidebarResult(g.winner) : Messages.sidebarStopped());
		} else {
			lines.add(Messages.sidebarPlayersLeft(runnersLeft, huntersLeft));
		}
		hud.setLines(lines);
	}

	// ================================================================== end of game

	private void checkWin(WinRules.Event event, String reason) {
		Game g = game;
		if (g == null || !(phase == Phase.HEADSTART || phase == Phase.RUNNING)) return;
		Optional<Winner> winner = WinRules.evaluate(g.settings.goal, event);
		winner.ifPresent(w -> end(g, w, reason, false));
	}

	private void end(Game g, @Nullable Winner winner, String reason, boolean stopped) {
		phase = Phase.ENDED;
		g.winner = winner;
		g.reason = reason;
		g.stopped = stopped;
		g.endedAtSeconds = g.runningSeconds;
		hud.hideTimeBar();

		// Release everybody: no frozen or waiting players, no compasses.
		for (UUID id : List.copyOf(g.frozenAt.keySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null) {
				unfreeze(player);
				player.setGameMode(GameType.SURVIVAL);
			}
		}
		g.frozenAt.clear();
		for (UUID id : List.copyOf(g.waiting.keySet())) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);
			if (player != null && !player.isDeadOrDying()) finishWaiting(player);
		}
		g.waiting.clear();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			ManhuntItems.removeCompasses(player.getInventory());
		}
		g.holders.clear();

		Component titleText = winner != null ? Messages.winnerTitle(winner, false) : Messages.gameStoppedTitle();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			title(player, titleText, Component.literal(reason).withStyle(ChatFormatting.GRAY));
		}
		if (winner == Winner.RUNNERS) {
			broadcastSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), 1.0F);
		} else if (winner == Winner.HUNTERS) {
			broadcastSound(SoundEvents.ENDER_DRAGON_GROWL, 1.0F);
		}
		sendSummary(g);
		updateSidebar(g);
		giveSettingsItemToHost();
		server.getPlayerList().broadcastSystemMessage(Messages.backToLobbyHint(), false);
		Manhunt.LOGGER.info("Manhunt game ended: {} ({})", winner == null ? "stopped" : winner, reason);
		version++;
	}

	private void sendSummary(Game g) {
		List<Component> lines = new ArrayList<>();
		lines.add(Messages.summaryHeader());
		lines.add(g.winner != null ? Messages.summaryResult(g.winner) : Messages.summaryStopped());
		lines.add(Messages.summaryLine(g.winner != null ? "Winning event" : "Reason", g.reason == null ? "-" : g.reason));
		lines.add(Messages.summaryLine("Duration", net.reysen.manhunt.logic.TimeFormat.clock(g.elapsedSeconds)));
		lines.add(Messages.summaryLine("Goal", Messages.goalShort(g.settings.goal, g.goalItemName, g.settings.timeLimitMinutes)));
		lines.add(Messages.summaryLine("Runner deaths", Integer.toString(g.runnerDeaths)));
		lines.add(Messages.summaryLine("Hunter deaths", Integer.toString(g.hunterDeaths)));
		lines.add(Messages.summaryLine("Seed", Long.toString(g.worlds.seed)));
		for (Component line : lines) {
			server.getPlayerList().broadcastSystemMessage(line, false);
		}
	}

	private void giveSettingsItemToHost() {
		if (phase != Phase.ENDED) return;
		UUID host = hosts.host();
		ServerPlayer player = host == null ? null : server.getPlayerList().getPlayer(host);
		if (player == null || player.isDeadOrDying()) return;
		Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (ManhuntItems.isSettingsItem(inventory.getItem(i))) return;
		}
		if (!inventory.add(ManhuntItems.settingsItem())) {
			player.sendSystemMessage(Messages.backToLobbyHint());
		}
	}

	/** Stop the current game. Generation is cancelled; a running game ends with no winner. */
	public @Nullable Component stop(String byName) {
		Game g = game;
		if (g == null) {
			return Messages.chat(Messages.STOP_DISABLED_LORE + ".", ChatFormatting.RED);
		}
		switch (phase) {
			case STARTING -> {
				server.getPlayerList().broadcastSystemMessage(Messages.gameStopped(byName), false);
				cancelStarting();
			}
			case HEADSTART, RUNNING -> {
				server.getPlayerList().broadcastSystemMessage(Messages.gameStopped(byName), false);
				end(g, null, "Stopped by " + byName, true);
			}
			default -> {
				return Messages.chat(Messages.STOP_DISABLED_LORE + ".", ChatFormatting.RED);
			}
		}
		return null;
	}

	/** Everyone back to the lobby. Stops a running game first. Returns false if there was no game. */
	public boolean backToLobby(String byName) {
		if (phase == Phase.STARTING || phase == Phase.HEADSTART || phase == Phase.RUNNING) {
			stop(byName);
		}
		if (game == null) {
			return false;
		}
		hud.hideTimeBar();
		hud.hideSidebar();
		hud.clearTeams();
		game = null;
		phase = Phase.LOBBY;
		GameWorlds.markCurrentForDeletion();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			enterLobby(player);
			player.sendSystemMessage(Messages.backToLobby());
			clearTitle(player);
		}
		resyncLobbyTeams();
		version++;
		return true;
	}

	// ================================================================== GUI / command helpers

	public int runnerCountMax() {
		int participants = 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (lobbyRole(player.getUUID()) != Role.SPECTATOR) participants++;
		}
		return Math.max(1, participants - 1);
	}

	public int[] roleCounts() {
		int[] counts = new int[3];
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			counts[displayRole(player.getUUID()).ordinal()]++;
		}
		return counts;
	}

	// ================================================================== small utils

	private static void title(ServerPlayer player, Component title, Component subtitle) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 30, 10));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	private static void clearTitle(ServerPlayer player) {
		player.connection.send(new ClientboundSetTitleTextPacket(Component.empty()));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.empty()));
	}

	public static void playSound(ServerPlayer player, SoundEvent sound, float pitch) {
		playSound(player, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), pitch);
	}

	public static void playSound(ServerPlayer player, Holder<SoundEvent> sound, float pitch) {
		player.connection.send(new ClientboundSoundPacket(sound, SoundSource.MASTER, player.getX(), player.getY(), player.getZ(),
			1.0F, pitch, player.getRandom().nextLong()));
	}

	private void broadcastSound(SoundEvent sound, float pitch) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			playSound(player, sound, pitch);
		}
	}
}
