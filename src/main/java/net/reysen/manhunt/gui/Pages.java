package net.reysen.manhunt.gui;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.reysen.manhunt.Messages;
import net.reysen.manhunt.game.GameManager;
import net.reysen.manhunt.logic.GameDifficulty;
import net.reysen.manhunt.logic.Goal;
import net.reysen.manhunt.logic.Phase;
import net.reysen.manhunt.logic.Role;
import net.reysen.manhunt.logic.RoleAssigner;
import net.reysen.manhunt.logic.RoleMode;
import net.reysen.manhunt.logic.Settings;

import java.util.List;
import java.util.function.IntConsumer;

/** All chest-menu pages: the settings pages for host/admins and the role picker for everyone else. */
public final class Pages {
	private Pages() {
	}

	private static final int[] START_SLOTS = {37, 38, 39, 46, 47, 48};
	private static final int[] STOP_SLOTS = {41, 42, 43, 50, 51, 52};

	private static GameManager manager() {
		GameManager manager = GameManager.get();
		if (manager == null) throw new IllegalStateException("Manhunt is not running");
		return manager;
	}

	private static boolean contains(int[] slots, int slot) {
		for (int s : slots) if (s == slot) return true;
		return false;
	}

	/** Base for host/admin pages: checks permission and the lobby phase before any change. */
	private abstract static class SettingsPage extends Page {
		SettingsPage(ServerPlayer viewer) {
			super(viewer);
		}

		boolean mayEdit() {
			GameManager manager = manager();
			if (!manager.canEdit(viewer)) {
				Gui.deny(viewer);
				viewer.sendSystemMessage(Messages.notAllowed());
				Gui.close(viewer);
				return false;
			}
			if (manager.phase() != Phase.LOBBY) {
				Gui.deny(viewer);
				viewer.sendSystemMessage(Messages.settingsLocked());
				return false;
			}
			return true;
		}

		/** Apply a settings change, persist it and play the click sound. */
		void apply(Runnable change) {
			if (!mayEdit()) return;
			change.run();
			manager().settingsChanged();
			Gui.click(viewer);
		}

		Settings settings() {
			return manager().settings();
		}

		boolean locked() {
			return manager().phase() != Phase.LOBBY;
		}

		/** Lore footer shared by all editable items. */
		Icon controls(Icon icon, String... lines) {
			icon.blank();
			if (locked()) {
				return icon.lore(Messages.LOCKED_IN_GAME, ChatFormatting.RED);
			}
			for (String line : lines) icon.hint(line);
			return icon;
		}

		Icon numeric(Item item, String name, String lore, String unit, int step, int bigStep) {
			Icon icon = Icon.of(item).name(name, ChatFormatting.AQUA).lore(lore);
			return controls(icon, Messages.clickInc(step + unit), Messages.clickDec(step + unit), Messages.clickShift(bigStep + unit));
		}

		void numericClick(Click click, int value, int min, int max, int step, int bigStep, IntConsumer setter) {
			int next = Settings.step(value, min, max, step, bigStep, click.direction(), click.shift());
			apply(() -> setter.accept(next));
		}

		void back(int slot) {
			if (slot == BACK_SLOT) {
				Gui.click(viewer);
				Gui.open(viewer, Main::new);
			}
		}
	}

	// ================================================================== main

	public static final class Main extends SettingsPage {
		public Main(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_MAIN;
		}

		@Override
		public void render(Container c) {
			GameManager m = manager();
			fill(c);
			int[] counts = m.roleCounts();
			c.setItem(4, Icon.of(Items.BOOK).name(Messages.INFO_TITLE, ChatFormatting.GOLD, ChatFormatting.BOLD)
				.lore(Messages.infoPhase(Messages.phaseName(m.phase())), ChatFormatting.WHITE)
				.lore(Messages.infoHost(m.hostName()))
				.lore(Messages.infoPlayers(counts[0], counts[1], counts[2]))
				.build());
			c.setItem(19, category(Items.PLAYER_HEAD, Messages.CAT_ROLES, Messages.CAT_ROLES_LORE));
			c.setItem(20, category(Items.DRAGON_HEAD, Messages.CAT_GOAL, Messages.CAT_GOAL_LORE));
			c.setItem(21, category(Items.COMPASS, Messages.CAT_COMPASS, Messages.CAT_COMPASS_LORE));
			c.setItem(22, category(Items.TOTEM_OF_UNDYING, Messages.CAT_LIVES, Messages.CAT_LIVES_LORE));
			c.setItem(23, category(Items.CLOCK, Messages.CAT_TIMERS, Messages.CAT_TIMERS_LORE));
			c.setItem(24, category(Items.GRASS_BLOCK, Messages.CAT_WORLD, Messages.CAT_WORLD_LORE));
			c.setItem(25, category(Items.GLOWSTONE_DUST, Messages.CAT_EXTRAS, Messages.CAT_EXTRAS_LORE));

			Phase phase = m.phase();
			ItemStack start = phase == Phase.LOBBY
				? Icon.of(Items.CONCRETE.pick(DyeColor.LIME)).name(Messages.START, ChatFormatting.GREEN, ChatFormatting.BOLD)
					.lore(Messages.START_LORE).blank().hint(Messages.CLICK_START).build()
				: Icon.of(Items.CONCRETE.pick(DyeColor.GRAY)).name(Messages.START, ChatFormatting.DARK_GRAY)
					.lore(Messages.START_DISABLED_LORE).build();
			for (int slot : START_SLOTS) c.setItem(slot, start.copy());

			ItemStack stop;
			if (phase == Phase.ENDED) {
				stop = Icon.of(Items.CONCRETE.pick(DyeColor.RED)).name(Messages.BACK_TO_LOBBY, ChatFormatting.RED, ChatFormatting.BOLD)
					.lore(Messages.BACK_TO_LOBBY_LORE).build();
			} else if (phase == Phase.LOBBY) {
				stop = Icon.of(Items.CONCRETE.pick(DyeColor.GRAY)).name(Messages.STOP, ChatFormatting.DARK_GRAY)
					.lore(Messages.STOP_DISABLED_LORE).build();
			} else {
				stop = Icon.of(Items.CONCRETE.pick(DyeColor.RED)).name(Messages.STOP, ChatFormatting.RED, ChatFormatting.BOLD)
					.lore(Messages.STOP_LORE).build();
			}
			for (int slot : STOP_SLOTS) c.setItem(slot, stop.copy());
			c.setItem(BACK_SLOT, Icon.of(Items.BARRIER).name(Messages.CLOSE, ChatFormatting.RED).build());
		}

		private static ItemStack category(Item item, String name, String lore) {
			return Icon.of(item).name(name, ChatFormatting.AQUA, ChatFormatting.BOLD).lore(lore).blank().hint(Messages.CLICK_OPEN).build();
		}

		@Override
		public void click(int slot, Click click) {
			GameManager m = manager();
			if (!m.canEdit(viewer)) {
				Gui.deny(viewer);
				Gui.close(viewer);
				return;
			}
			switch (slot) {
				case 19 -> nav(p -> new Roles(p, 0));
				case 20 -> nav(Goals::new);
				case 21 -> nav(CompassSettings::new);
				case 22 -> nav(Lives::new);
				case 23 -> nav(Timers::new);
				case 24 -> nav(World::new);
				case 25 -> nav(Extras::new);
				case BACK_SLOT -> {
					Gui.click(viewer);
					Gui.close(viewer);
				}
				default -> {
					if (contains(START_SLOTS, slot)) {
						if (m.phase() != Phase.LOBBY) {
							Gui.deny(viewer);
							return;
						}
						Component error = m.start(viewer.getGameProfile().name(), false);
						if (error != null) {
							Gui.deny(viewer);
							viewer.sendSystemMessage(error);
						} else {
							Gui.click(viewer);
							Gui.close(viewer);
						}
					} else if (contains(STOP_SLOTS, slot)) {
						String by = viewer.getGameProfile().name();
						switch (m.phase()) {
							case LOBBY -> Gui.deny(viewer);
							case ENDED -> {
								Gui.click(viewer);
								Gui.close(viewer);
								m.defer(() -> m.backToLobby(by));
							}
							default -> {
								Gui.click(viewer);
								m.stop(by);
							}
						}
					}
				}
			}
		}

		private void nav(java.util.function.Function<ServerPlayer, Page> factory) {
			Gui.click(viewer);
			Gui.open(viewer, factory);
		}
	}

	// ================================================================== roles

	public static final class Roles extends SettingsPage {
		private static final int PER_PAGE = 36;
		private final int pageIndex;

		public Roles(ServerPlayer viewer, int pageIndex) {
			super(viewer);
			this.pageIndex = pageIndex;
		}

		@Override
		public String title() {
			return Messages.GUI_ROLES;
		}

		private List<ServerPlayer> players() {
			return manager().onlinePlayers();
		}

		@Override
		public void render(Container c) {
			GameManager m = manager();
			Settings s = settings();
			fill(c);
			List<ServerPlayer> players = players();
			int from = pageIndex * PER_PAGE;
			ItemStack empty = ItemStack.EMPTY;
			for (int i = 0; i < PER_PAGE; i++) {
				int index = from + i;
				if (index >= players.size()) {
					c.setItem(i, empty);
					continue;
				}
				ServerPlayer p = players.get(index);
				Role role = m.displayRole(p.getUUID());
				Icon head = Icon.head(p).name(p.getGameProfile().name(), Messages.roleColor(role), ChatFormatting.BOLD);
				head.lore("Role: " + Messages.headRole(role, s.roleMode), Messages.roleColor(role));
				if (m.hostId() != null && m.hostId().equals(p.getUUID())) head.lore(Messages.HEAD_HOST, ChatFormatting.GOLD);
				if (m.isHandPicked(p.getUUID()) && role == Role.HUNTER) head.lore(Messages.HEAD_COMPASS_PICKED, ChatFormatting.AQUA);
				head.blank();
				if (!locked()) {
					if (s.roleMode == RoleMode.RANDOM) {
						head.hint(Messages.HEAD_LEFT_RANDOM);
					} else {
						head.hint(Messages.HEAD_LEFT).hint(Messages.HEAD_RIGHT);
					}
					head.hint(Messages.HEAD_SHIFT_LEFT);
				}
				head.hint(Messages.HEAD_SHIFT_RIGHT);
				head.glint(m.isHandPicked(p.getUUID()) && role == Role.HUNTER);
				c.setItem(i, head.build());
			}

			c.setItem(38, controls(Icon.of(Items.COMPARATOR).name(Messages.roleModeItem(s.roleMode), ChatFormatting.AQUA)
				.lore(Messages.roleModeLore(s.roleMode)), Messages.CLICK_LEFT_NEXT, Messages.CLICK_RIGHT_PREV).build());
			Icon lock = Icon.of(Items.TRIPWIRE_HOOK).name(Messages.lockItem(s.rolesLocked), ChatFormatting.AQUA).lore(Messages.LOCK_LORE);
			if (s.roleMode != RoleMode.PLAYERS_PICK) lock.lore(Messages.ONLY_PLAYERS_PICK, ChatFormatting.DARK_GRAY);
			c.setItem(40, controls(lock, Messages.CLICK_TOGGLE).glint(s.rolesLocked).build());
			int cap = m.runnerCountMax();
			Icon count = Icon.of(Items.RABBIT_FOOT).name(Messages.runnerCountItem(s.randomRunnerCount), ChatFormatting.AQUA)
				.lore(Messages.RUNNER_COUNT_LORE);
			if (s.randomRunnerCount > cap) count.lore(Messages.maxForPlayers(cap), ChatFormatting.GOLD);
			if (s.roleMode != RoleMode.RANDOM) count.lore(Messages.ONLY_RANDOM, ChatFormatting.DARK_GRAY);
			c.setItem(42, controls(count, Messages.clickInc("1"), Messages.clickDec("1"), Messages.clickShift("5")).count(s.randomRunnerCount).build());

			if (pageIndex > 0) c.setItem(45, Icon.of(Items.ARROW).name(Messages.PREV_PAGE, ChatFormatting.WHITE).build());
			if (from + PER_PAGE < players.size()) c.setItem(53, Icon.of(Items.ARROW).name(Messages.NEXT_PAGE, ChatFormatting.WHITE).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			GameManager m = manager();
			Settings s = settings();
			if (slot < PER_PAGE) {
				List<ServerPlayer> players = players();
				int index = pageIndex * PER_PAGE + slot;
				if (index >= players.size()) return;
				ServerPlayer target = players.get(index);
				if (click.shift() && click.right()) {
					if (!m.canEdit(viewer)) {
						Gui.deny(viewer);
						return;
					}
					Gui.click(viewer);
					m.transferHost(target);
					viewer.sendSystemMessage(Messages.hostTransferred(target.getGameProfile().name()));
					if (!m.canEdit(viewer)) Gui.close(viewer);
					return;
				}
				if (!mayEdit()) return;
				Role current = m.lobbyRole(target.getUUID());
				if (click.shift()) {
					if (current != Role.HUNTER) {
						Gui.deny(viewer);
						return;
					}
					m.toggleHandPicked(target);
				} else if (s.roleMode == RoleMode.RANDOM) {
					m.setLobbyRole(target, current == Role.SPECTATOR ? Role.HUNTER : Role.SPECTATOR, viewer);
				} else {
					m.setLobbyRole(target, click.right() ? current.previous() : current.next(), viewer);
				}
				Gui.click(viewer);
				return;
			}
			switch (slot) {
				case 38 -> {
					RoleMode[] modes = RoleMode.values();
					int next = (s.roleMode.ordinal() + click.direction() + modes.length) % modes.length;
					apply(() -> s.roleMode = modes[next]);
					m.resyncLobbyTeams();
				}
				case 40 -> apply(() -> s.rolesLocked = !s.rolesLocked);
				case 42 -> numericClick(click, s.randomRunnerCount, Settings.RUNNER_COUNT_MIN, Settings.RUNNER_COUNT_MAX, 1, 5,
					s::setRandomRunnerCount);
				case 45 -> {
					if (pageIndex > 0) {
						Gui.click(viewer);
						Gui.open(viewer, p -> new Roles(p, pageIndex - 1));
					}
				}
				case 53 -> {
					if ((pageIndex + 1) * PER_PAGE < players().size()) {
						Gui.click(viewer);
						Gui.open(viewer, p -> new Roles(p, pageIndex + 1));
					}
				}
				default -> back(slot);
			}
		}
	}

	// ================================================================== goal

	public static final class Goals extends SettingsPage {
		public Goals(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_GOAL;
		}

		private static Item goalIcon(Goal goal, Settings s) {
			return switch (goal) {
				case KILL_DRAGON -> Items.DRAGON_HEAD;
				case ENTER_END -> Items.ENDER_EYE;
				case SURVIVE -> Items.CLOCK;
				case OBTAIN_ITEM -> goalItem(s);
			};
		}

		static Item goalItem(Settings s) {
			Identifier id = Identifier.tryParse(s.goalItem);
			Item item = id == null ? Items.BLAZE_ROD : BuiltInRegistries.ITEM.getOptional(id).orElse(Items.BLAZE_ROD);
			return item == Items.AIR ? Items.BLAZE_ROD : item;
		}

		@Override
		public void render(Container c) {
			Settings s = settings();
			fill(c);
			int[] slots = {19, 21, 23, 25};
			Goal[] goals = Goal.values();
			for (int i = 0; i < goals.length; i++) {
				Goal goal = goals[i];
				boolean selected = s.goal == goal;
				Icon icon = Icon.of(goalIcon(goal, s))
					.name(Messages.goalItem(goal), selected ? ChatFormatting.GREEN : ChatFormatting.AQUA, ChatFormatting.BOLD)
					.lore(Messages.goalLore(goal));
				if (selected) {
					icon.blank().lore(Messages.SELECTED, ChatFormatting.GREEN);
				} else {
					controls(icon, Messages.CLICK_SELECT);
				}
				c.setItem(slots[i], icon.glint(selected).build());
			}
			c.setItem(30, numeric(Items.CLOCK, Messages.timeLimitItem(s.timeLimitMinutes), Messages.TIME_LIMIT_LORE, " min", 5, 30).build());
			c.setItem(32, controls(Icon.of(goalItem(s)).name(Messages.goalItemItem(s.goalItem), ChatFormatting.AQUA)
				.lore(Messages.GOAL_ITEM_LORE), Messages.GOAL_ITEM_CLICK).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			Settings s = settings();
			switch (slot) {
				case 19 -> apply(() -> s.goal = Goal.KILL_DRAGON);
				case 21 -> apply(() -> s.goal = Goal.ENTER_END);
				case 23 -> apply(() -> s.goal = Goal.SURVIVE);
				case 25 -> apply(() -> s.goal = Goal.OBTAIN_ITEM);
				case 30 -> numericClick(click, s.timeLimitMinutes, Settings.TIME_LIMIT_MIN, Settings.TIME_LIMIT_MAX,
					Settings.TIME_LIMIT_STEP, 30, s::setTimeLimitMinutes);
				case 32 -> {
					if (mayEdit()) {
						Gui.click(viewer);
						Dialogs.openGoalItem(viewer);
					}
				}
				default -> back(slot);
			}
		}
	}

	// ================================================================== compass

	public static final class CompassSettings extends SettingsPage {
		public CompassSettings(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_COMPASS;
		}

		@Override
		public void render(Container c) {
			Settings s = settings();
			fill(c);
			c.setItem(20, controls(Icon.of(Items.COMPASS).name(Messages.compassToggleItem(s.compassEnabled),
				s.compassEnabled ? ChatFormatting.GREEN : ChatFormatting.RED).lore(Messages.COMPASS_TOGGLE_LORE), Messages.CLICK_TOGGLE)
				.glint(s.compassEnabled).build());
			Icon holders = Icon.of(Items.IRON_SWORD).name(Messages.compassHoldersItem(s.compassHolders), ChatFormatting.AQUA)
				.lore(Messages.COMPASS_HOLDERS_LORE).lore(Messages.COMPASS_HOLDERS_ZERO, ChatFormatting.DARK_GRAY);
			c.setItem(22, controls(holders, Messages.clickInc("1"), Messages.clickDec("1"), Messages.clickShift("5"))
				.count(Math.max(1, s.compassHolders)).build());
			c.setItem(24, controls(Icon.of(Items.HOPPER).name(Messages.compassSelectionItem(s.compassHandPicked), ChatFormatting.AQUA)
				.lore(Messages.COMPASS_SELECTION_LORE).lore(Messages.COMPASS_SELECTION_LORE_2), Messages.CLICK_TOGGLE).build());
			c.setItem(31, Icon.of(Items.PLAYER_HEAD).name(Messages.COMPASS_PICK_SHORTCUT, ChatFormatting.AQUA)
				.lore(Messages.COMPASS_PICK_SHORTCUT_LORE).blank().hint(Messages.CLICK_OPEN).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			Settings s = settings();
			switch (slot) {
				case 20 -> apply(() -> s.compassEnabled = !s.compassEnabled);
				case 22 -> numericClick(click, s.compassHolders, Settings.COMPASS_HOLDERS_ALL, Settings.COMPASS_HOLDERS_MAX, 1, 5,
					s::setCompassHolders);
				case 24 -> apply(() -> s.compassHandPicked = !s.compassHandPicked);
				case 31 -> {
					Gui.click(viewer);
					Gui.open(viewer, p -> new Roles(p, 0));
				}
				default -> back(slot);
			}
		}
	}

	// ================================================================== lives and respawn

	public static final class Lives extends SettingsPage {
		public Lives(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_LIVES;
		}

		@Override
		public void render(Container c) {
			Settings s = settings();
			fill(c);
			c.setItem(20, numeric(Items.TOTEM_OF_UNDYING, Messages.livesItem(s.runnerLives), Messages.LIVES_LORE, "", 1, 5)
				.count(s.runnerLives).build());
			c.setItem(22, controls(Icon.of(Items.CHEST).name(Messages.keepInventoryItem(s.runnerKeepInventory),
				s.runnerKeepInventory ? ChatFormatting.GREEN : ChatFormatting.RED).lore(Messages.KEEP_INVENTORY_LORE), Messages.CLICK_TOGGLE)
				.glint(s.runnerKeepInventory).build());
			c.setItem(24, numeric(Items.SKELETON_SKULL, Messages.respawnItem(s.hunterRespawnSeconds), Messages.RESPAWN_LORE, " s",
				Settings.RESPAWN_STEP, 30).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			Settings s = settings();
			switch (slot) {
				case 20 -> numericClick(click, s.runnerLives, Settings.LIVES_MIN, Settings.LIVES_MAX, 1, 5, s::setRunnerLives);
				case 22 -> apply(() -> s.runnerKeepInventory = !s.runnerKeepInventory);
				case 24 -> numericClick(click, s.hunterRespawnSeconds, Settings.RESPAWN_MIN, Settings.RESPAWN_MAX,
					Settings.RESPAWN_STEP, 30, s::setHunterRespawnSeconds);
				default -> back(slot);
			}
		}
	}

	// ================================================================== timers

	public static final class Timers extends SettingsPage {
		public Timers(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_TIMERS;
		}

		@Override
		public void render(Container c) {
			Settings s = settings();
			fill(c);
			c.setItem(20, numeric(Items.FEATHER, Messages.headStartItem(s.headStartSeconds), Messages.HEADSTART_LORE, " s",
				Settings.HEADSTART_STEP, 30).build());
			c.setItem(24, numeric(Items.CLOCK, Messages.timeLimitItem(s.timeLimitMinutes), Messages.TIME_LIMIT_LORE, " min",
				Settings.TIME_LIMIT_STEP, 30).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			Settings s = settings();
			switch (slot) {
				case 20 -> numericClick(click, s.headStartSeconds, Settings.HEADSTART_MIN, Settings.HEADSTART_MAX,
					Settings.HEADSTART_STEP, 30, s::setHeadStartSeconds);
				case 24 -> numericClick(click, s.timeLimitMinutes, Settings.TIME_LIMIT_MIN, Settings.TIME_LIMIT_MAX,
					Settings.TIME_LIMIT_STEP, 30, s::setTimeLimitMinutes);
				default -> back(slot);
			}
		}
	}

	// ================================================================== world

	public static final class World extends SettingsPage {
		public World(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_WORLD;
		}

		@Override
		public void render(Container c) {
			Settings s = settings();
			fill(c);
			c.setItem(20, controls(Icon.of(Items.WHEAT_SEEDS).name(Messages.seedItem(s.seed), ChatFormatting.AQUA)
				.lore(Messages.SEED_LORE), Messages.SEED_LEFT, Messages.SEED_RIGHT).build());
			Icon reuse = Icon.of(Items.RECOVERY_COMPASS).name(Messages.REUSE_SEED, ChatFormatting.AQUA).lore(Messages.lastSeed(s.lastSeed));
			c.setItem(22, (s.lastSeed == null ? reuse : controls(reuse, Messages.CLICK_USE)).build());
			c.setItem(24, controls(Icon.of(Items.ZOMBIE_HEAD).name(Messages.difficultyItem(s.difficulty), ChatFormatting.AQUA)
				.lore(Messages.DIFFICULTY_LORE), Messages.CLICK_LEFT_NEXT, Messages.CLICK_RIGHT_PREV).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			Settings s = settings();
			switch (slot) {
				case 20 -> {
					if (click.right()) {
						apply(() -> s.setSeed(""));
					} else if (mayEdit()) {
						Gui.click(viewer);
						Dialogs.openSeed(viewer);
					}
				}
				case 22 -> {
					if (s.lastSeed == null) {
						Gui.deny(viewer);
					} else {
						apply(() -> s.setSeed(Long.toString(s.lastSeed)));
					}
				}
				case 24 -> {
					GameDifficulty[] values = GameDifficulty.values();
					int next = (s.difficulty.ordinal() + click.direction() + values.length) % values.length;
					apply(() -> s.difficulty = values[next]);
				}
				default -> back(slot);
			}
		}
	}

	// ================================================================== extras

	public static final class Extras extends SettingsPage {
		public Extras(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_EXTRAS;
		}

		@Override
		public void render(Container c) {
			Settings s = settings();
			fill(c);
			c.setItem(20, controls(Icon.of(Items.GLOWSTONE_DUST).name(Messages.glowItem(s.glowEnabled),
				s.glowEnabled ? ChatFormatting.GREEN : ChatFormatting.RED).lore(Messages.GLOW_LORE), Messages.CLICK_TOGGLE)
				.glint(s.glowEnabled).build());
			c.setItem(22, numeric(Items.CLOCK, Messages.glowIntervalItem(s.glowIntervalMinutes), Messages.GLOW_INTERVAL_LORE, " min", 1, 5)
				.count(s.glowIntervalMinutes).build());
			c.setItem(24, numeric(Items.GLOWSTONE, Messages.glowDurationItem(s.glowDurationSeconds), Messages.GLOW_DURATION_LORE, " s", 1, 5)
				.count(s.glowDurationSeconds).build());
			c.setItem(BACK_SLOT, backButton());
		}

		@Override
		public void click(int slot, Click click) {
			Settings s = settings();
			switch (slot) {
				case 20 -> apply(() -> s.glowEnabled = !s.glowEnabled);
				case 22 -> numericClick(click, s.glowIntervalMinutes, Settings.GLOW_INTERVAL_MIN, Settings.GLOW_INTERVAL_MAX, 1, 5,
					s::setGlowIntervalMinutes);
				case 24 -> numericClick(click, s.glowDurationSeconds, Settings.GLOW_DURATION_MIN, Settings.GLOW_DURATION_MAX, 1, 5,
					s::setGlowDurationSeconds);
				default -> back(slot);
			}
		}
	}

	// ================================================================== role picker (everyone)

	public static final class RolePicker extends Page {
		private static final int[] SLOTS = {20, 22, 24};

		public RolePicker(ServerPlayer viewer) {
			super(viewer);
		}

		@Override
		public String title() {
			return Messages.GUI_PICKER;
		}

		private String disabledReason() {
			GameManager m = manager();
			Settings s = m.settings();
			if (m.phase() != Phase.LOBBY) return Messages.PICKER_DISABLED_GAME;
			if (s.roleMode == RoleMode.HOST_ASSIGNS) return Messages.PICKER_DISABLED_HOST;
			if (s.roleMode == RoleMode.RANDOM) return Messages.PICKER_DISABLED_RANDOM;
			if (s.rolesLocked) return Messages.PICKER_DISABLED_LOCKED;
			return null;
		}

		@Override
		public void render(Container c) {
			GameManager m = manager();
			Role mine = m.displayRole(viewer.getUUID());
			String reason = disabledReason();
			fill(c);
			c.setItem(4, Icon.head(viewer).name(viewer.getGameProfile().name(), Messages.roleColor(mine), ChatFormatting.BOLD)
				.lore(Messages.pickerInfo(mine, m.settings().roleMode)).build());
			Item[] items = {Items.FEATHER, Items.IRON_SWORD, Items.ENDER_EYE};
			Role[] roles = Role.values();
			for (int i = 0; i < roles.length; i++) {
				Role role = roles[i];
				boolean current = role == mine;
				Icon icon = Icon.of(items[i]).name(Messages.pickerRole(role), reason == null ? Messages.roleColor(role) : ChatFormatting.DARK_GRAY,
					ChatFormatting.BOLD).lore(Messages.pickerRoleLore(role));
				icon.blank();
				if (current) icon.lore(Messages.PICKER_CURRENT, ChatFormatting.GREEN);
				if (reason != null) {
					icon.lore(reason, ChatFormatting.RED);
				} else if (!current) {
					icon.hint(Messages.PICKER_CLICK);
				}
				c.setItem(SLOTS[i], icon.glint(current).build());
			}
			c.setItem(BACK_SLOT, Icon.of(Items.BARRIER).name(Messages.CLOSE, ChatFormatting.RED).build());
		}

		@Override
		public void click(int slot, Click click) {
			if (slot == BACK_SLOT) {
				Gui.click(viewer);
				Gui.close(viewer);
				return;
			}
			for (int i = 0; i < SLOTS.length; i++) {
				if (SLOTS[i] != slot) continue;
				GameManager m = manager();
				String reason = disabledReason();
				if (reason != null || !RoleAssigner.canPlayerPick(m.settings().roleMode, m.settings().rolesLocked)) {
					Gui.deny(viewer);
					if (reason != null) viewer.sendSystemMessage(Messages.chat(reason, ChatFormatting.RED));
					return;
				}
				Gui.click(viewer);
				m.setLobbyRole(viewer, Role.values()[i], null);
				return;
			}
		}
	}
}
