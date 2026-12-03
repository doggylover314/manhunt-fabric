package net.reysen.manhunt.world;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.reysen.manhunt.Manhunt;
import org.jspecify.annotations.Nullable;
import xyz.nucleoid.fantasy.Fantasy;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.fantasy.RuntimeLevelHandle;
import xyz.nucleoid.fantasy.util.VoidChunkGenerator;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Owns the lobby dimension and the per-game dimension sets (overworld, Nether, End), all created at runtime
 * through Fantasy. Static so that the few mixins can ask "is this a game level?" cheaply.
 * All methods must be called on the server thread.
 */
public final class GameWorlds {
	public static final String NAMESPACE = Manhunt.MOD_ID;
	public static final Identifier LOBBY_ID = Identifier.fromNamespaceAndPath(NAMESPACE, "lobby");
	private static final String GAME_PREFIX = "game";
	/** Top face of the platform is y = 64, players stand at y = 65. */
	public static final int PLATFORM_Y = 64;
	public static final int PLATFORM_RADIUS = 5;
	public static final Vec3 LOBBY_SPAWN = new Vec3(0.5, PLATFORM_Y + 1, 0.5);
	/** Players below this height in the lobby are put back on the platform. */
	public static final int LOBBY_VOID_Y = PLATFORM_Y - 20;

	private static @Nullable ServerLevel lobby;
	private static @Nullable GameSet current;
	private static final List<GameSet> markedForDeletion = new ArrayList<>();
	private static int nextGameNumber = 1;

	private GameWorlds() {
	}

	/** One game's three dimensions. */
	public static final class GameSet {
		public final long seed;
		public final RuntimeLevelHandle overworldHandle;
		public final RuntimeLevelHandle netherHandle;
		public final RuntimeLevelHandle endHandle;
		public final ServerLevel overworld;
		public final ServerLevel nether;
		public final ServerLevel end;
		/** Exact game spawn, set once the spawn area has loaded. */
		public @Nullable BlockPos spawn;

		GameSet(long seed, RuntimeLevelHandle overworld, RuntimeLevelHandle nether, RuntimeLevelHandle end) {
			this.seed = seed;
			this.overworldHandle = overworld;
			this.netherHandle = nether;
			this.endHandle = end;
			this.overworld = overworld.asLevel();
			this.nether = nether.asLevel();
			this.end = end.asLevel();
		}

		boolean contains(Level level) {
			return level == overworld || level == nether || level == end;
		}

		void delete() {
			overworldHandle.delete();
			netherHandle.delete();
			endHandle.delete();
		}
	}

	// ------------------------------------------------------------------ lifecycle

	/**
	 * Delete game dimension folders left behind by a crash or kill. Never touches the lobby.
	 * Returns true if anything was deleted (a game was interrupted).
	 */
	public static boolean deleteStaleGameFolders(MinecraftServer server) {
		Path dir = DimensionType.getStorageFolder(
			ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, Identifier.fromNamespaceAndPath(NAMESPACE, "x")),
			server.getWorldPath(LevelResource.ROOT)).getParent();
		if (dir == null || !Files.isDirectory(dir)) {
			return false;
		}
		boolean deleted = false;
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, GAME_PREFIX + "*")) {
			for (Path child : stream) {
				deleteRecursively(child);
				deleted = true;
				Manhunt.LOGGER.info("Deleted stale game world folder {}", child.getFileName());
			}
		} catch (IOException e) {
			Manhunt.LOGGER.warn("Could not clean up stale game worlds: {}", e.getMessage());
		}
		return deleted;
	}

	private static void deleteRecursively(Path path) throws IOException {
		try (Stream<Path> walk = Files.walk(path)) {
			for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
				Files.deleteIfExists(p);
			}
		}
	}

	/** Open (or create) the persistent lobby and make it the server's spawn dimension. */
	public static ServerLevel openLobby(MinecraftServer server) {
		RuntimeLevelConfig config = new RuntimeLevelConfig()
			.setDimensionType(Fantasy.DEFAULT_DIM_TYPE)
			.setGenerator(new VoidChunkGenerator(server))
			.setShouldTickTime(false)
			.setClockTime(Fantasy.DEFAULT_CLOCK, 6000, true)
			.setDifficulty(Difficulty.PEACEFUL)
			.setMirrorOverworldGameRules(true)
			.setGameRule(GameRules.ADVANCE_WEATHER, false)
			.setGameRule(GameRules.RESPAWN_RADIUS, 0)
			.setGameRule(GameRules.SPAWN_MOBS, false)
			.setGameRule(GameRules.SPAWN_MONSTERS, false);
		RuntimeLevelHandle handle = Fantasy.get(server).getOrOpenPersistentLevel(LOBBY_ID, config);
		ServerLevel level = handle.asLevel();
		lobby = level;
		buildPlatform(level);
		server.setRespawnData(LevelData.RespawnData.of(level.dimension(), BlockPos.containing(LOBBY_SPAWN), 0.0F, 0.0F));
		return level;
	}

	private static void buildPlatform(ServerLevel level) {
		BlockPos center = new BlockPos(0, PLATFORM_Y, 0);
		level.getChunk(center); // void chunk, generates instantly
		if (!level.getBlockState(center).isAir()) {
			return;
		}
		BlockState border = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		BlockState floor = Blocks.SMOOTH_QUARTZ.defaultBlockState();
		BlockState accent = Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState();
		int r = PLATFORM_RADIUS;
		for (int x = -r; x <= r; x++) {
			for (int z = -r; z <= r; z++) {
				BlockState state;
				if (Math.abs(x) == r || Math.abs(z) == r) {
					state = border;
				} else if (x == 0 || z == 0) {
					state = accent;
				} else {
					state = floor;
				}
				level.setBlock(new BlockPos(x, PLATFORM_Y, z), state, Block.UPDATE_CLIENTS);
			}
		}
		BlockState post = Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState();
		BlockState lantern = Blocks.LANTERN.defaultBlockState();
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				BlockPos corner = new BlockPos(sx * r, PLATFORM_Y + 1, sz * r);
				level.setBlock(corner, post, Block.UPDATE_CLIENTS);
				level.setBlock(corner.above(), lantern, Block.UPDATE_CLIENTS);
			}
		}
	}

	/**
	 * Create a fresh dimension set for a game. The previous set (if any) must have been marked for deletion first.
	 * Chunk generation itself happens asynchronously when chunks are requested.
	 */
	public static GameSet createGameSet(MinecraftServer server, long seed, Difficulty difficulty) {
		Fantasy fantasy = Fantasy.get(server);
		int number = nextGameNumber++;
		ServerLevel vanillaOverworld = server.overworld();
		ServerLevel vanillaNether = server.getLevel(Level.NETHER);
		ServerLevel vanillaEnd = server.getLevel(Level.END);
		RuntimeLevelHandle overworld = fantasy.openTemporaryLevel(gameId(number, "overworld"),
			gameConfig(seed, difficulty, BuiltinDimensionTypes.OVERWORLD, vanillaOverworld.getChunkSource().getGenerator(), true));
		RuntimeLevelHandle nether = fantasy.openTemporaryLevel(gameId(number, "nether"),
			gameConfig(seed, difficulty, BuiltinDimensionTypes.NETHER, generatorOf(vanillaNether, vanillaOverworld), false));
		RuntimeLevelHandle end = fantasy.openTemporaryLevel(gameId(number, "end"),
			gameConfig(seed, difficulty, BuiltinDimensionTypes.END, generatorOf(vanillaEnd, vanillaOverworld), false));
		GameSet set = new GameSet(seed, overworld, nether, end);
		current = set;
		return set;
	}

	private static ChunkGenerator generatorOf(@Nullable ServerLevel vanilla, ServerLevel fallback) {
		return (vanilla != null ? vanilla : fallback).getChunkSource().getGenerator();
	}

	private static Identifier gameId(int number, String dimension) {
		return Identifier.fromNamespaceAndPath(NAMESPACE, GAME_PREFIX + number + "_" + dimension);
	}

	private static RuntimeLevelConfig gameConfig(long seed, Difficulty difficulty, ResourceKey<DimensionType> type,
			ChunkGenerator generator, boolean tickTime) {
		return new RuntimeLevelConfig()
			.setSeed(seed)
			.setDimensionType(type)
			.setGenerator(generator)
			.setShouldTickTime(tickTime)
			.setDifficulty(difficulty)
			.setMirrorOverworldGameRules(true);
	}

	/** Remember the current set for deletion on the next game start or server stop. */
	public static void markCurrentForDeletion() {
		if (current != null) {
			markedForDeletion.add(current);
			current = null;
		}
	}

	/** Delete every set marked for deletion. Players must already have left those levels. */
	public static void deleteMarked() {
		for (GameSet set : markedForDeletion) {
			set.delete();
		}
		markedForDeletion.clear();
	}

	public static void onServerStopped() {
		lobby = null;
		current = null;
		markedForDeletion.clear();
		nextGameNumber = 1;
	}

	// ------------------------------------------------------------------ queries (also used by mixins)

	public static @Nullable ServerLevel lobby() {
		return lobby;
	}

	public static @Nullable GameSet current() {
		return current;
	}

	public static boolean isLobby(Level level) {
		return level != null && level == lobby;
	}

	public static boolean isCurrentGameLevel(Level level) {
		return current != null && current.contains(level);
	}

	/** Any game level, current or marked for deletion. Used for portal routing. */
	private static @Nullable GameSet setOf(Level level) {
		if (current != null && current.contains(level)) {
			return current;
		}
		for (GameSet set : markedForDeletion) {
			if (set.contains(level)) {
				return set;
			}
		}
		return null;
	}

	public static boolean isGameOverworld(Level level) {
		GameSet set = setOf(level);
		return set != null && set.overworld == level;
	}

	public static boolean isGameNether(Level level) {
		GameSet set = setOf(level);
		return set != null && set.nether == level;
	}

	public static boolean isGameEnd(Level level) {
		GameSet set = setOf(level);
		return set != null && set.end == level;
	}

	/** Target of a Nether portal used in a game level, or null for vanilla handling. */
	public static @Nullable ServerLevel netherPortalTarget(Level from) {
		GameSet set = setOf(from);
		if (set == null) return null;
		if (from == set.overworld) return set.nether;
		if (from == set.nether) return set.overworld;
		return null;
	}

	/** The game set a level belongs to, or null. */
	public static @Nullable GameSet gameSetOf(Level level) {
		return setOf(level);
	}

	/** Spawn of a game set: the computed spawn, or the overworld origin as a fallback. */
	public static BlockPos spawnOf(GameSet set) {
		return set.spawn != null ? set.spawn : new BlockPos(0, set.overworld.getSeaLevel() + 1, 0);
	}

	/** True when weather should only be driven by the game overworld (avoids ticking the shared weather twice). */
	public static boolean shouldSkipVanillaOverworldWeather(Level level) {
		return current != null && level.dimension() == Level.OVERWORLD;
	}
}
