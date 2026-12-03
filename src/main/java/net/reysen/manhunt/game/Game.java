package net.reysen.manhunt.game;

import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.reysen.manhunt.logic.Role;
import net.reysen.manhunt.logic.Settings;
import net.reysen.manhunt.logic.Winner;
import net.reysen.manhunt.world.GameWorlds;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** State of one game, from world generation until the host goes back to the lobby. */
final class Game {
	/** A dead hunter waiting to respawn. */
	record Waiting(ServerLevel level, Vec3 pos, float yRot, float xRot, long untilTick) {
	}

	final GameWorlds.GameSet worlds;
	/** Settings frozen at game start. */
	final Settings settings;
	final Item goalItem;
	final String goalItemName;
	final String startedBy;
	final long startTick;

	/** Everyone who takes part, spectators included. Insertion order is used for display. */
	final Map<UUID, Role> roles = new LinkedHashMap<>();
	/** Last known names, so offline players still show up in the sidebar and summary. */
	final Map<UUID, String> names = new HashMap<>();
	final Map<UUID, Integer> lives = new HashMap<>();
	/** Participants that have been teleported into the game world at least once. */
	final Set<UUID> entered = new HashSet<>();
	/** Runners fixed at game start, as a list so per-tick checks need no iterator. */
	final java.util.List<UUID> runnerIds = new java.util.ArrayList<>();

	// generation
	@Nullable CompletableFuture<?> spawnLoad;
	@Nullable ChunkPos spawnChunk;

	// timers (seconds)
	int headStartLeft;
	long elapsedSeconds;
	long runningSeconds;
	int runnersOfflineSeconds;

	// stats
	int runnerDeaths;
	int hunterDeaths;

	// compass
	Set<UUID> holders = new LinkedHashSet<>();
	final Map<UUID, UUID> targets = new HashMap<>();
	final Map<UUID, GlobalPos> sentTargets = new HashMap<>();

	// hunters
	final Map<UUID, Vec3> frozenAt = new HashMap<>();
	final Map<UUID, Waiting> waiting = new HashMap<>();

	// runners whose inventory was kept at their last death (consumed on respawn)
	final Set<UUID> keptInventory = new HashSet<>();

	// result
	@Nullable Winner winner;
	boolean stopped;
	@Nullable String reason;
	long endedAtSeconds;

	Game(GameWorlds.GameSet worlds, Settings settings, Item goalItem, String goalItemName, String startedBy, long startTick) {
		this.worlds = worlds;
		this.settings = settings;
		this.goalItem = goalItem;
		this.goalItemName = goalItemName;
		this.startedBy = startedBy;
		this.startTick = startTick;
	}

	Role role(UUID id) {
		return roles.get(id);
	}

	boolean isRunner(UUID id) {
		return roles.get(id) == Role.RUNNER;
	}

	boolean isHunter(UUID id) {
		return roles.get(id) == Role.HUNTER;
	}

	String name(UUID id) {
		return names.getOrDefault(id, "?");
	}
}
