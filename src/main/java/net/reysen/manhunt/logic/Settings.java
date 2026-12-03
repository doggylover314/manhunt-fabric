package net.reysen.manhunt.logic;

/**
 * All host-editable settings. Plain fields so Gson can persist them to {@code config/manhunt.json}.
 * Every setter clamps to the allowed range; {@link #sanitize()} repairs values loaded from disk.
 */
public final class Settings {
	public static final int RUNNER_COUNT_MIN = 1;
	/** Upper bound stored on disk. The effective maximum is players - 1 and is applied at start. */
	public static final int RUNNER_COUNT_MAX = 99;
	public static final int TIME_LIMIT_MIN = 5;
	public static final int TIME_LIMIT_MAX = 240;
	public static final int TIME_LIMIT_STEP = 5;
	public static final int COMPASS_HOLDERS_ALL = 0;
	public static final int COMPASS_HOLDERS_MAX = 99;
	public static final int LIVES_MIN = 1;
	public static final int LIVES_MAX = 10;
	public static final int RESPAWN_MIN = 0;
	public static final int RESPAWN_MAX = 120;
	public static final int RESPAWN_STEP = 5;
	public static final int HEADSTART_MIN = 0;
	public static final int HEADSTART_MAX = 300;
	public static final int HEADSTART_STEP = 5;
	public static final int GLOW_INTERVAL_MIN = 1;
	public static final int GLOW_INTERVAL_MAX = 30;
	public static final int GLOW_DURATION_MIN = 3;
	public static final int GLOW_DURATION_MAX = 30;
	public static final int SEED_MAX_LENGTH = 32;
	public static final String DEFAULT_GOAL_ITEM = "minecraft:blaze_rod";

	public RoleMode roleMode = RoleMode.HOST_ASSIGNS;
	public boolean rolesLocked = false;
	public int randomRunnerCount = 1;
	public Goal goal = Goal.KILL_DRAGON;
	public int timeLimitMinutes = 60;
	public String goalItem = DEFAULT_GOAL_ITEM;
	public boolean compassEnabled = true;
	/** 0 means every hunter gets a compass. */
	public int compassHolders = COMPASS_HOLDERS_ALL;
	/** False = random holders each game, true = host hand-picked holders are used first. */
	public boolean compassHandPicked = false;
	public int runnerLives = 1;
	public boolean runnerKeepInventory = true;
	public int hunterRespawnSeconds = 10;
	public int headStartSeconds = 30;
	public boolean glowEnabled = false;
	public int glowIntervalMinutes = 5;
	public int glowDurationSeconds = 10;
	public GameDifficulty difficulty = GameDifficulty.NORMAL;
	/** Empty means a random seed for every game. */
	public String seed = "";
	/** Seed used by the last started game, if any. */
	public Long lastSeed = null;

	public static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	/** Clamp to [min, max] and snap down to a multiple of {@code step} counted from {@code min}. */
	public static int clampStep(int value, int min, int max, int step) {
		int clamped = clamp(value, min, max);
		int snapped = min + ((clamped - min) / step) * step;
		return clamp(snapped, min, max);
	}

	/**
	 * Move {@code value} by one step in {@code direction} (+1 or -1), or by {@code bigStep} when {@code big} is set,
	 * clamped to the range. Used by every numeric GUI button.
	 */
	public static int step(int value, int min, int max, int step, int bigStep, int direction, boolean big) {
		int delta = (big ? bigStep : step) * Integer.signum(direction);
		long next = (long) value + delta;
		if (next > max) next = max;
		if (next < min) next = min;
		return (int) next;
	}

	/** Effective runner count for random mode given the number of non-spectator players. */
	public static int effectiveRunnerCount(int wanted, int participants) {
		if (participants < 2) {
			return 0;
		}
		return clamp(wanted, RUNNER_COUNT_MIN, participants - 1);
	}

	/** Effective number of compass holders for {@code hunters} hunters. */
	public static int effectiveCompassHolders(int setting, int hunters) {
		if (setting <= COMPASS_HOLDERS_ALL) {
			return hunters;
		}
		return Math.min(setting, hunters);
	}

	public void setRandomRunnerCount(int value) {
		this.randomRunnerCount = clamp(value, RUNNER_COUNT_MIN, RUNNER_COUNT_MAX);
	}

	public void setTimeLimitMinutes(int value) {
		this.timeLimitMinutes = clampStep(value, TIME_LIMIT_MIN, TIME_LIMIT_MAX, TIME_LIMIT_STEP);
	}

	public void setCompassHolders(int value) {
		this.compassHolders = clamp(value, COMPASS_HOLDERS_ALL, COMPASS_HOLDERS_MAX);
	}

	public void setRunnerLives(int value) {
		this.runnerLives = clamp(value, LIVES_MIN, LIVES_MAX);
	}

	public void setHunterRespawnSeconds(int value) {
		this.hunterRespawnSeconds = clampStep(value, RESPAWN_MIN, RESPAWN_MAX, RESPAWN_STEP);
	}

	public void setHeadStartSeconds(int value) {
		this.headStartSeconds = clampStep(value, HEADSTART_MIN, HEADSTART_MAX, HEADSTART_STEP);
	}

	public void setGlowIntervalMinutes(int value) {
		this.glowIntervalMinutes = clamp(value, GLOW_INTERVAL_MIN, GLOW_INTERVAL_MAX);
	}

	public void setGlowDurationSeconds(int value) {
		this.glowDurationSeconds = clamp(value, GLOW_DURATION_MIN, GLOW_DURATION_MAX);
	}

	public void setSeed(String value) {
		String trimmed = value == null ? "" : value.trim();
		if (trimmed.length() > SEED_MAX_LENGTH) {
			trimmed = trimmed.substring(0, SEED_MAX_LENGTH);
		}
		this.seed = trimmed;
	}

	/** Independent copy, used to freeze the settings for a running game. */
	public Settings copy() {
		Settings c = new Settings();
		c.roleMode = roleMode;
		c.rolesLocked = rolesLocked;
		c.randomRunnerCount = randomRunnerCount;
		c.goal = goal;
		c.timeLimitMinutes = timeLimitMinutes;
		c.goalItem = goalItem;
		c.compassEnabled = compassEnabled;
		c.compassHolders = compassHolders;
		c.compassHandPicked = compassHandPicked;
		c.runnerLives = runnerLives;
		c.runnerKeepInventory = runnerKeepInventory;
		c.hunterRespawnSeconds = hunterRespawnSeconds;
		c.headStartSeconds = headStartSeconds;
		c.glowEnabled = glowEnabled;
		c.glowIntervalMinutes = glowIntervalMinutes;
		c.glowDurationSeconds = glowDurationSeconds;
		c.difficulty = difficulty;
		c.seed = seed;
		c.lastSeed = lastSeed;
		return c;
	}

	/** Repair anything that came from a hand-edited or outdated config file. */
	public Settings sanitize() {
		if (roleMode == null) roleMode = RoleMode.HOST_ASSIGNS;
		if (goal == null) goal = Goal.KILL_DRAGON;
		if (difficulty == null) difficulty = GameDifficulty.NORMAL;
		if (goalItem == null || goalItem.isBlank()) goalItem = DEFAULT_GOAL_ITEM;
		setRandomRunnerCount(randomRunnerCount);
		setTimeLimitMinutes(timeLimitMinutes);
		setCompassHolders(compassHolders);
		setRunnerLives(runnerLives);
		setHunterRespawnSeconds(hunterRespawnSeconds);
		setHeadStartSeconds(headStartSeconds);
		setGlowIntervalMinutes(glowIntervalMinutes);
		setGlowDurationSeconds(glowDurationSeconds);
		setSeed(seed);
		return this;
	}
}
