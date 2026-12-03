package net.reysen.manhunt;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.reysen.manhunt.logic.GameDifficulty;
import net.reysen.manhunt.logic.Goal;
import net.reysen.manhunt.logic.Role;
import net.reysen.manhunt.logic.RoleMode;
import net.reysen.manhunt.logic.TimeFormat;
import net.reysen.manhunt.logic.Winner;

/**
 * Every piece of player-facing text lives here so it can be edited in one place.
 * Plain English, no em-dashes. Item names and lore are built non-italic by the GUI code.
 */
public final class Messages {
	private Messages() {
	}

	// ---------------------------------------------------------------- helpers

	public static MutableComponent text(String s, ChatFormatting... formats) {
		return Component.literal(s).withStyle(formats);
	}

	private static MutableComponent prefix() {
		return Component.literal("[Manhunt] ").withStyle(ChatFormatting.GOLD);
	}

	/** Chat line with the mod prefix. */
	public static MutableComponent chat(String s, ChatFormatting color) {
		return prefix().append(Component.literal(s).withStyle(color));
	}

	public static MutableComponent chat(Component body) {
		return prefix().append(body);
	}

	public static String onOff(boolean value) {
		return value ? "On" : "Off";
	}

	public static String yesNo(boolean value) {
		return value ? "Yes" : "No";
	}

	// ---------------------------------------------------------------- names

	public static String roleName(Role role) {
		return switch (role) {
			case RUNNER -> "Runner";
			case HUNTER -> "Hunter";
			case SPECTATOR -> "Spectator";
		};
	}

	public static ChatFormatting roleColor(Role role) {
		return switch (role) {
			case RUNNER -> ChatFormatting.GREEN;
			case HUNTER -> ChatFormatting.RED;
			case SPECTATOR -> ChatFormatting.GRAY;
		};
	}

	public static MutableComponent role(Role role) {
		return text(roleName(role), roleColor(role));
	}

	public static String teamName(Role role) {
		return switch (role) {
			case RUNNER -> "Runners";
			case HUNTER -> "Hunters";
			case SPECTATOR -> "Spectators";
		};
	}

	public static String goalName(Goal goal) {
		return switch (goal) {
			case KILL_DRAGON -> "Kill the Ender Dragon";
			case ENTER_END -> "Enter the End";
			case SURVIVE -> "Survive the time limit";
			case OBTAIN_ITEM -> "Obtain an item";
		};
	}

	public static String goalShort(Goal goal, String itemName, int timeLimitMinutes) {
		return switch (goal) {
			case KILL_DRAGON -> "Kill the dragon";
			case ENTER_END -> "Enter the End";
			case SURVIVE -> "Survive " + timeLimitMinutes + " min";
			case OBTAIN_ITEM -> "Get " + itemName;
		};
	}

	public static String roleModeName(RoleMode mode) {
		return switch (mode) {
			case HOST_ASSIGNS -> "Host assigns";
			case PLAYERS_PICK -> "Players pick";
			case RANDOM -> "Random";
		};
	}

	public static String difficultyName(GameDifficulty difficulty) {
		return switch (difficulty) {
			case PEACEFUL -> "Peaceful";
			case EASY -> "Easy";
			case NORMAL -> "Normal";
			case HARD -> "Hard";
		};
	}

	public static String winnerTitle(Winner winner) {
		return winner == Winner.RUNNERS ? "Runners win!" : "Hunters win!";
	}

	public static ChatFormatting winnerColor(Winner winner) {
		return winner == Winner.RUNNERS ? ChatFormatting.GREEN : ChatFormatting.RED;
	}

	// ---------------------------------------------------------------- lobby / host

	public static final String SETTINGS_ITEM = "Manhunt Settings";
	public static final String SETTINGS_ITEM_LORE = "Right-click to open the settings";
	public static final String PICKER_ITEM = "Pick role";
	public static final String PICKER_ITEM_LORE = "Right-click to choose your role";

	public static Component becameHost(String name) {
		return chat(name + " is now the host.", ChatFormatting.YELLOW);
	}

	public static Component youAreHost() {
		return chat("You are the host. Use the Nether Star or /manhunt to change settings.", ChatFormatting.YELLOW);
	}

	public static Component welcome() {
		return chat("Welcome! Use the item in your hotbar or /manhunt.", ChatFormatting.AQUA);
	}

	public static Component notAllowed() {
		return chat("Only the host or an admin can do that.", ChatFormatting.RED);
	}

	public static Component consoleNeedsPlayer() {
		return chat("This needs a player. Use /manhunt start, stop, lobby or host from the console.", ChatFormatting.RED);
	}

	public static Component playerNotFound() {
		return chat("That player is not online.", ChatFormatting.RED);
	}

	public static Component settingsLocked() {
		return chat("Settings can only be changed in the lobby.", ChatFormatting.RED);
	}

	public static Component rolePicked(Role role) {
		return chat(Component.literal("Your role is now ").withStyle(ChatFormatting.GRAY).append(role(role)).append(text(".", ChatFormatting.GRAY)));
	}

	public static Component roleSetBy(Role role, String by) {
		return chat(Component.literal(by + " set your role to ").withStyle(ChatFormatting.GRAY).append(role(role)).append(text(".", ChatFormatting.GRAY)));
	}

	// ---------------------------------------------------------------- game flow

	public static Component cannotStart(String reason) {
		return chat("Cannot start: " + reason, ChatFormatting.RED);
	}

	public static final String NEED_RUNNER = "at least 1 runner is needed.";
	public static final String NEED_HUNTER = "at least 1 hunter is needed.";
	public static final String ALREADY_RUNNING = "a game is already running.";
	public static final String NOT_IN_LOBBY = "go back to the lobby first.";
	public static final String WORLDS_NOT_READY = "the lobby world is not ready.";
	public static final String ALREADY_IN_LOBBY = "No game to leave, everyone is already in the lobby.";

	public static Component gameStarting(String by) {
		return chat(by + " started a game. Generating the world...", ChatFormatting.YELLOW);
	}

	public static final String GENERATING = "Generating world...";

	public static Component generatingProgress(int percent) {
		return text(GENERATING + " " + percent + "%", ChatFormatting.YELLOW);
	}

	public static Component generationFailed() {
		return chat("World generation failed. Check the server log.", ChatFormatting.RED);
	}

	public static Component seedInfo(long seed) {
		return chat("Seed: " + seed, ChatFormatting.GRAY);
	}

	public static Component headStartTitleRunner() {
		return text("Run!", ChatFormatting.GREEN, ChatFormatting.BOLD);
	}

	public static Component headStartTitleHunter() {
		return text("Wait...", ChatFormatting.RED, ChatFormatting.BOLD);
	}

	public static Component headStartTitleSpectator() {
		return text("Head start", ChatFormatting.YELLOW, ChatFormatting.BOLD);
	}

	public static Component headStartSubtitle(int seconds) {
		return text("Hunters are released in " + seconds + "s", ChatFormatting.GRAY);
	}

	public static Component headStartActionBar(int seconds) {
		return text("Hunters released in " + seconds + "s", ChatFormatting.YELLOW);
	}

	public static Component countdownNumber(int seconds) {
		return text(Integer.toString(seconds), ChatFormatting.GOLD, ChatFormatting.BOLD);
	}

	public static Component huntersReleasedTitle() {
		return text("Go!", ChatFormatting.RED, ChatFormatting.BOLD);
	}

	public static Component huntersReleasedChat() {
		return chat("The hunters have been released!", ChatFormatting.RED);
	}

	public static Component frozenActionBar() {
		return text("You are frozen until the head start ends", ChatFormatting.AQUA);
	}

	public static Component gameStopped(String by) {
		return chat("The game was stopped by " + by + ".", ChatFormatting.YELLOW);
	}

	public static Component gameStoppedTitle() {
		return text("Game stopped", ChatFormatting.YELLOW, ChatFormatting.BOLD);
	}

	public static Component backToLobby() {
		return chat("Back in the lobby. The host can start a new game.", ChatFormatting.AQUA);
	}

	public static Component backToLobbyHint() {
		return chat("The host can return everyone to the lobby with the settings item or /manhunt lobby.", ChatFormatting.GRAY);
	}

	public static Component joinedAsSpectator() {
		return chat("A game is running. You are spectating.", ChatFormatting.GRAY);
	}

	public static Component rejoined(Role role) {
		return chat(Component.literal("Welcome back! You are a ").withStyle(ChatFormatting.GRAY).append(role(role)).append(text(".", ChatFormatting.GRAY)));
	}

	public static Component serverRestartCancelled() {
		return chat("The previous game ended because the server restarted.", ChatFormatting.GRAY);
	}

	// ---------------------------------------------------------------- in game events

	public static Component runnerDied(String name, int livesLeft) {
		String lives = livesLeft == 1 ? "1 life" : livesLeft + " lives";
		return chat(name + " died and has " + lives + " left.", ChatFormatting.YELLOW);
	}

	public static Component runnerOutOfLives(String name) {
		return chat(name + " lost their last life!", ChatFormatting.RED);
	}

	public static Component respawnTitle() {
		return text("You died", ChatFormatting.RED, ChatFormatting.BOLD);
	}

	public static Component respawnSubtitle(int seconds) {
		return text("Respawning in " + seconds + "s", ChatFormatting.GRAY);
	}

	public static Component runnersRevealed() {
		return chat("Runners revealed!", ChatFormatting.AQUA);
	}

	public static Component trackingActionBar(String name) {
		return text("Tracking: " + name, ChatFormatting.AQUA);
	}

	public static Component noRunnerToTrack() {
		return text("No runner online to track", ChatFormatting.GRAY);
	}

	public static Component runnersOfflineWarning(int secondsLeft) {
		return chat("All runners are offline. Hunters win in " + TimeFormat.clock(secondsLeft) + " unless a runner returns.", ChatFormatting.GRAY);
	}

	public static final String COMPASS_NAME = "Tracking Compass";
	public static final String COMPASS_LORE_1 = "Points at the tracked runner";
	public static final String COMPASS_LORE_2 = "Right-click to switch target";

	public static Component compassLoreTarget(String name) {
		return text("Tracking: " + name, ChatFormatting.GRAY);
	}

	// ---------------------------------------------------------------- game end

	public static Component winnerTitle(Winner winner, boolean stopped) {
		return text(winnerTitle(winner), winnerColor(winner), ChatFormatting.BOLD);
	}

	public static String reasonDragon(String by) {
		return by == null ? "The Ender Dragon was killed" : by + " killed the Ender Dragon";
	}

	public static String reasonEnteredEnd(String by) {
		return by + " entered the End";
	}

	public static String reasonSurvived() {
		return "The runners survived the time limit";
	}

	public static String reasonItem(String by, String item) {
		return by + " obtained " + item;
	}

	public static String reasonOutOfLives(String runner, String killer) {
		return killer == null ? runner + " ran out of lives" : killer + " took " + runner + "'s last life";
	}

	public static String reasonOffline() {
		return "All runners were offline for 5 minutes";
	}

	public static Component summaryHeader() {
		return text("---------- Manhunt summary ----------", ChatFormatting.GOLD);
	}

	public static Component summaryLine(String label, String value) {
		return text(label + ": ", ChatFormatting.GRAY).append(text(value, ChatFormatting.WHITE));
	}

	public static Component summaryResult(Winner winner) {
		return text("Result: ", ChatFormatting.GRAY).append(text(winnerTitle(winner), winnerColor(winner), ChatFormatting.BOLD));
	}

	public static Component summaryStopped() {
		return text("Result: ", ChatFormatting.GRAY).append(text("Stopped, no winner", ChatFormatting.YELLOW));
	}

	// ---------------------------------------------------------------- HUD

	public static final String SIDEBAR_TITLE = "Manhunt";

	public static Component sidebarTime(long seconds) {
		return text("Time: ", ChatFormatting.GRAY).append(text(TimeFormat.clock(seconds), ChatFormatting.WHITE));
	}

	public static Component sidebarHeadStart(int seconds) {
		return text("Head start: ", ChatFormatting.GRAY).append(text(seconds + "s", ChatFormatting.YELLOW));
	}

	public static Component sidebarGoal(String goal) {
		return text("Goal: ", ChatFormatting.GRAY).append(text(goal, ChatFormatting.WHITE));
	}

	public static Component sidebarRunnersHeader() {
		return text("Runners", ChatFormatting.GREEN, ChatFormatting.BOLD);
	}

	public static Component sidebarRunner(String name, int lives, boolean online) {
		MutableComponent line = text(" " + name + " ", online ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY);
		String hearts = lives <= 0 ? "out" : lives + (lives == 1 ? " life" : " lives");
		return line.append(text(hearts, lives <= 0 ? ChatFormatting.DARK_RED : ChatFormatting.RED));
	}

	public static Component sidebarMore(int count) {
		return text(" +" + count + " more", ChatFormatting.DARK_GRAY);
	}

	public static Component sidebarPlayersLeft(int runners, int hunters) {
		return text("Players left: ", ChatFormatting.GRAY)
			.append(text(Integer.toString(runners), ChatFormatting.GREEN))
			.append(text(" vs ", ChatFormatting.GRAY))
			.append(text(Integer.toString(hunters), ChatFormatting.RED));
	}

	public static Component sidebarResult(Winner winner) {
		return text(winnerTitle(winner), winnerColor(winner), ChatFormatting.BOLD);
	}

	public static Component sidebarStopped() {
		return text("Game stopped", ChatFormatting.YELLOW);
	}

	public static Component bossBarTimeLeft(long seconds) {
		return text("Time left: " + TimeFormat.clock(seconds), ChatFormatting.YELLOW);
	}

	// ---------------------------------------------------------------- GUI titles

	public static final String GUI_MAIN = "Manhunt Settings";
	public static final String GUI_ROLES = "Manhunt: Roles";
	public static final String GUI_GOAL = "Manhunt: Goal";
	public static final String GUI_COMPASS = "Manhunt: Compass";
	public static final String GUI_LIVES = "Manhunt: Lives and Respawn";
	public static final String GUI_TIMERS = "Manhunt: Timers";
	public static final String GUI_WORLD = "Manhunt: World";
	public static final String GUI_EXTRAS = "Manhunt: Extras";
	public static final String GUI_PICKER = "Pick your role";

	// ---------------------------------------------------------------- GUI common

	public static final String BACK = "Back";
	public static final String BACK_LORE = "Return to the main page";
	public static final String CLOSE = "Close";
	public static final String PREV_PAGE = "Previous page";
	public static final String NEXT_PAGE = "Next page";
	public static final String CLICK_LEFT_NEXT = "Left click: next";
	public static final String CLICK_RIGHT_PREV = "Right click: previous";
	public static final String CLICK_TOGGLE = "Click to toggle";
	public static final String CLICK_OPEN = "Click to open";
	public static final String CLICK_SELECT = "Click to select";
	public static final String CLICK_START = "Click to start";
	public static final String CLICK_USE = "Click to use it";
	public static final String SELECTED = "Selected";
	public static final String LOCKED_IN_GAME = "Locked while a game is running";

	public static String clickInc(String amount) {
		return "Left click: +" + amount;
	}

	public static String clickDec(String amount) {
		return "Right click: -" + amount;
	}

	public static String clickShift(String amount) {
		return "Shift click: +/-" + amount;
	}

	public static String current(String value) {
		return "Current: " + value;
	}

	// ---------------------------------------------------------------- GUI main page

	public static final String INFO_TITLE = "Manhunt";

	public static String infoPhase(String phase) {
		return "Phase: " + phase;
	}

	public static String infoHost(String host) {
		return "Host: " + host;
	}

	public static String infoPlayers(int runners, int hunters, int spectators) {
		return "Runners " + runners + ", hunters " + hunters + ", spectators " + spectators;
	}

	public static String phaseName(net.reysen.manhunt.logic.Phase phase) {
		return switch (phase) {
			case LOBBY -> "Lobby";
			case STARTING -> "Generating world";
			case HEADSTART -> "Head start";
			case RUNNING -> "Running";
			case ENDED -> "Finished";
		};
	}

	public static final String CAT_ROLES = "Roles";
	public static final String CAT_ROLES_LORE = "Assign roles, role mode, host";
	public static final String CAT_GOAL = "Goal";
	public static final String CAT_GOAL_LORE = "What the runners must do";
	public static final String CAT_COMPASS = "Compass";
	public static final String CAT_COMPASS_LORE = "Tracking compass for hunters";
	public static final String CAT_LIVES = "Lives and Respawn";
	public static final String CAT_LIVES_LORE = "Runner lives, hunter respawn";
	public static final String CAT_TIMERS = "Timers";
	public static final String CAT_TIMERS_LORE = "Head start and time limit";
	public static final String CAT_WORLD = "World";
	public static final String CAT_WORLD_LORE = "Seed and difficulty";
	public static final String CAT_EXTRAS = "Extras";
	public static final String CAT_EXTRAS_LORE = "Runner glow pulse";

	public static final String START = "Start game";
	public static final String START_LORE = "Generates a fresh world and starts";
	public static final String START_DISABLED_LORE = "A game is already running";
	public static final String STOP = "Stop game";
	public static final String STOP_LORE = "Ends the game with no winner";
	public static final String STOP_DISABLED_LORE = "No game is running";
	public static final String BACK_TO_LOBBY = "Back to lobby";
	public static final String BACK_TO_LOBBY_LORE = "Teleports everyone to the lobby";

	// ---------------------------------------------------------------- GUI roles page

	public static String headRole(Role role, RoleMode mode) {
		if (mode == RoleMode.RANDOM && role != Role.SPECTATOR) {
			return "In the random draw";
		}
		return roleName(role);
	}

	public static final String HEAD_HOST = "Host";
	public static final String HEAD_COMPASS_PICKED = "Hand-picked compass holder";
	public static final String HEAD_LEFT = "Left click: next role";
	public static final String HEAD_RIGHT = "Right click: previous role";
	public static final String HEAD_LEFT_RANDOM = "Click: toggle spectator";
	public static final String HEAD_SHIFT_LEFT = "Shift + left click: hand-pick compass";
	public static final String HEAD_SHIFT_RIGHT = "Shift + right click: make host";

	public static String roleModeItem(RoleMode mode) {
		return "Role mode: " + roleModeName(mode);
	}

	public static String roleModeLore(RoleMode mode) {
		return switch (mode) {
			case HOST_ASSIGNS -> "The host sets every role here";
			case PLAYERS_PICK -> "Players choose their own role";
			case RANDOM -> "Runners are drawn when the game starts";
		};
	}

	public static String lockItem(boolean locked) {
		return "Roles locked: " + yesNo(locked);
	}

	public static final String LOCK_LORE = "Stops players from changing roles";
	public static final String ONLY_PLAYERS_PICK = "Only used in Players pick mode";

	public static String runnerCountItem(int count) {
		return "Random runners: " + count;
	}

	public static final String RUNNER_COUNT_LORE = "How many runners are drawn";
	public static final String ONLY_RANDOM = "Only used in Random mode";

	public static String maxForPlayers(int max) {
		return "Capped at " + max + " for the players online";
	}

	// ---------------------------------------------------------------- GUI goal page

	public static String goalItem(Goal goal) {
		return goalName(goal);
	}

	public static String goalLore(Goal goal) {
		return switch (goal) {
			case KILL_DRAGON -> "Runners win by killing the dragon";
			case ENTER_END -> "Runners win when one enters the End";
			case SURVIVE -> "Runners win if alive when time runs out";
			case OBTAIN_ITEM -> "Runners win by getting the goal item";
		};
	}

	public static String timeLimitItem(int minutes) {
		return "Time limit: " + minutes + " min";
	}

	public static final String TIME_LIMIT_LORE = "Used by the Survive goal";

	public static String goalItemItem(String id) {
		return "Goal item: " + id;
	}

	public static final String GOAL_ITEM_LORE = "Used by the Obtain item goal";
	public static final String GOAL_ITEM_CLICK = "Click to type an item id";

	// ---------------------------------------------------------------- GUI compass page

	public static String compassToggleItem(boolean on) {
		return "Tracking compass: " + onOff(on);
	}

	public static final String COMPASS_TOGGLE_LORE = "Hunters get a compass that tracks runners";

	public static String compassHoldersItem(int holders) {
		return holders <= 0 ? "Compass holders: All hunters" : "Compass holders: " + holders;
	}

	public static final String COMPASS_HOLDERS_LORE = "How many hunters get a compass";
	public static final String COMPASS_HOLDERS_ZERO = "Go below 1 for all hunters";

	public static String compassSelectionItem(boolean handPicked) {
		return "Holder selection: " + (handPicked ? "Hand-picked first" : "Random each game");
	}

	public static final String COMPASS_SELECTION_LORE = "Hand-pick hunters on the Roles page";
	public static final String COMPASS_SELECTION_LORE_2 = "with shift + left click on their head";
	public static final String COMPASS_PICK_SHORTCUT = "Hand-pick holders";
	public static final String COMPASS_PICK_SHORTCUT_LORE = "Opens the Roles page";

	// ---------------------------------------------------------------- GUI lives page

	public static String livesItem(int lives) {
		return "Runner lives: " + lives;
	}

	public static final String LIVES_LORE = "Runners lose when one runs out";

	public static String keepInventoryItem(boolean on) {
		return "Runner keep inventory: " + onOff(on);
	}

	public static final String KEEP_INVENTORY_LORE = "Runners keep items when they die";

	public static String respawnItem(int seconds) {
		return "Hunter respawn timer: " + seconds + " s";
	}

	public static final String RESPAWN_LORE = "Dead hunters wait this long, 0 is instant";

	// ---------------------------------------------------------------- GUI timers page

	public static String headStartItem(int seconds) {
		return "Head start: " + seconds + " s";
	}

	public static final String HEADSTART_LORE = "Hunters are frozen for this long";

	// ---------------------------------------------------------------- GUI world page

	public static String seedItem(String seed) {
		return seed.isEmpty() ? "Seed: Random" : "Seed: " + seed;
	}

	public static final String SEED_LORE = "Numbers and text work like vanilla";
	public static final String SEED_LEFT = "Left click: type a seed";
	public static final String SEED_RIGHT = "Right click: random seed";
	public static final String REUSE_SEED = "Reuse last seed";

	public static String lastSeed(Long seed) {
		return seed == null ? "No game has been played yet" : "Last seed: " + seed;
	}

	public static String difficultyItem(GameDifficulty difficulty) {
		return "Difficulty: " + difficultyName(difficulty);
	}

	public static final String DIFFICULTY_LORE = "Difficulty of the game worlds";

	// ---------------------------------------------------------------- GUI extras page

	public static String glowItem(boolean on) {
		return "Runner glow pulse: " + onOff(on);
	}

	public static final String GLOW_LORE = "All runners glow now and then";

	public static String glowIntervalItem(int minutes) {
		return "Glow every: " + minutes + " min";
	}

	public static String glowDurationItem(int seconds) {
		return "Glow duration: " + seconds + " s";
	}

	public static final String GLOW_INTERVAL_LORE = "Time between pulses";
	public static final String GLOW_DURATION_LORE = "How long runners glow";

	// ---------------------------------------------------------------- role picker

	public static String pickerRole(Role role) {
		return roleName(role);
	}

	public static String pickerRoleLore(Role role) {
		return switch (role) {
			case RUNNER -> "Beat the game before you are caught";
			case HUNTER -> "Hunt the runners down";
			case SPECTATOR -> "Watch the game";
		};
	}

	public static final String PICKER_CURRENT = "Your current role";
	public static final String PICKER_CLICK = "Click to pick";
	public static final String PICKER_DISABLED_HOST = "Role picking is off: the host assigns roles";
	public static final String PICKER_DISABLED_RANDOM = "Role picking is off: roles are drawn at random";
	public static final String PICKER_DISABLED_LOCKED = "Role picking is off: the host locked roles";
	public static final String PICKER_DISABLED_GAME = "Roles cannot change during a game";

	public static String pickerInfo(Role role, RoleMode mode) {
		return "You are " + roleName(role) + ", mode: " + roleModeName(mode);
	}

	// ---------------------------------------------------------------- dialogs

	public static final String DIALOG_SEED_TITLE = "World seed";
	public static final String DIALOG_SEED_BODY = "Type a number or any text, like on the vanilla Create World screen. Leave it empty for a random seed.";
	public static final String DIALOG_SEED_LABEL = "Seed";
	public static final String DIALOG_ITEM_TITLE = "Goal item";
	public static final String DIALOG_ITEM_BODY = "Type an item id, for example minecraft:blaze_rod or diamond.";
	public static final String DIALOG_ITEM_LABEL = "Item id";
	public static final String DIALOG_SAVE = "Save";
	public static final String DIALOG_CANCEL = "Cancel";

	public static Component seedSet(String seed) {
		return chat(seed.isEmpty() ? "Seed set to random." : "Seed set to " + seed + ".", ChatFormatting.GREEN);
	}

	public static Component goalItemSet(String id) {
		return chat("Goal item set to " + id + ".", ChatFormatting.GREEN);
	}

	public static Component invalidItem(String text) {
		return chat("\"" + text + "\" is not a valid item id.", ChatFormatting.RED);
	}

	public static Component hostTransferred(String name) {
		return chat("Host handed over to " + name + ".", ChatFormatting.YELLOW);
	}
}
