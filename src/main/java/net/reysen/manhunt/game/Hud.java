package net.reysen.manhunt.game;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.numbers.BlankFormat;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.TeamColor;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.reysen.manhunt.Messages;
import net.reysen.manhunt.logic.Role;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Vanilla scoreboard teams, the sidebar and the boss bars. Nothing here needs a client mod. */
public final class Hud {
	private static final String OBJECTIVE = "manhunt";
	private static final String TEAM_RUNNERS = "manhunt_runners";
	private static final String TEAM_HUNTERS = "manhunt_hunters";
	private static final String TEAM_SPECTATORS = "manhunt_spectators";
	private static final int MAX_LINES = 15;

	private final MinecraftServer server;
	private final ScoreHolder[] holders = new ScoreHolder[MAX_LINES];
	private final Component[] shown = new Component[MAX_LINES];
	private int shownCount;
	private @Nullable Objective objective;
	private @Nullable ServerBossEvent timeBar;
	private @Nullable ServerBossEvent progressBar;

	public Hud(MinecraftServer server) {
		this.server = server;
		for (int i = 0; i < MAX_LINES; i++) {
			holders[i] = ScoreHolder.forNameOnly("manhunt_line_" + i);
		}
	}

	private ServerScoreboard scoreboard() {
		return server.getScoreboard();
	}

	/** Remove anything a previous run left in scoreboard.dat. */
	public void cleanup() {
		hideSidebar();
		ServerScoreboard board = scoreboard();
		Objective stale = board.getObjective(OBJECTIVE);
		if (stale != null) {
			board.removeObjective(stale);
		}
		for (String name : List.of(TEAM_RUNNERS, TEAM_HUNTERS, TEAM_SPECTATORS)) {
			PlayerTeam team = board.getPlayerTeam(name);
			if (team != null) {
				board.removePlayerTeam(team);
			}
		}
	}

	// ------------------------------------------------------------------ teams

	private PlayerTeam team(Role role) {
		String name = switch (role) {
			case RUNNER -> TEAM_RUNNERS;
			case HUNTER -> TEAM_HUNTERS;
			case SPECTATOR -> TEAM_SPECTATORS;
		};
		ServerScoreboard board = scoreboard();
		PlayerTeam team = board.getPlayerTeam(name);
		if (team == null) {
			team = board.addPlayerTeam(name);
			team.setDisplayName(Component.literal(Messages.teamName(role)));
			team.setColor(Optional.of(switch (role) {
				case RUNNER -> TeamColor.GREEN;
				case HUNTER -> TeamColor.RED;
				case SPECTATOR -> TeamColor.GRAY;
			}));
		}
		return team;
	}

	/** Put a player name in the team for {@code role}, or remove them from our teams when role is null. */
	public void setTeam(String playerName, @Nullable Role role) {
		ServerScoreboard board = scoreboard();
		PlayerTeam currentTeam = board.getPlayersTeam(playerName);
		if (role == null) {
			if (currentTeam != null && isOurTeam(currentTeam)) {
				board.removePlayerFromTeam(playerName, currentTeam);
			}
			return;
		}
		PlayerTeam target = team(role);
		if (currentTeam != target) {
			board.addPlayerToTeam(playerName, target);
		}
	}

	private static boolean isOurTeam(PlayerTeam team) {
		String name = team.getName();
		return name.equals(TEAM_RUNNERS) || name.equals(TEAM_HUNTERS) || name.equals(TEAM_SPECTATORS);
	}

	public void clearTeams() {
		ServerScoreboard board = scoreboard();
		for (Role role : Role.values()) {
			PlayerTeam team = board.getPlayerTeam(switch (role) {
				case RUNNER -> TEAM_RUNNERS;
				case HUNTER -> TEAM_HUNTERS;
				case SPECTATOR -> TEAM_SPECTATORS;
			});
			if (team != null) {
				for (String member : List.copyOf(team.getPlayers())) {
					board.removePlayerFromTeam(member, team);
				}
			}
		}
	}

	// ------------------------------------------------------------------ sidebar

	public void showSidebar() {
		ServerScoreboard board = scoreboard();
		if (objective == null) {
			Objective existing = board.getObjective(OBJECTIVE);
			if (existing != null) {
				board.removeObjective(existing);
			}
			objective = board.addObjective(OBJECTIVE, ObjectiveCriteria.DUMMY,
				Component.literal(Messages.SIDEBAR_TITLE).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				ObjectiveCriteria.RenderType.INTEGER, false, BlankFormat.INSTANCE);
			shownCount = 0;
			java.util.Arrays.fill(shown, null);
		}
		board.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
	}

	/** Update the sidebar. Only lines whose text changed are sent to clients. */
	public void setLines(List<Component> lines) {
		if (objective == null) {
			return;
		}
		ServerScoreboard board = scoreboard();
		int count = Math.min(lines.size(), MAX_LINES);
		for (int i = 0; i < count; i++) {
			Component line = lines.get(i);
			if (i >= shownCount || !line.equals(shown[i])) {
				ScoreAccess score = board.getOrCreatePlayerScore(holders[i], objective);
				score.set(MAX_LINES - i);
				score.display(line);
				shown[i] = line;
			}
		}
		for (int i = count; i < shownCount; i++) {
			board.resetSinglePlayerScore(holders[i], objective);
			shown[i] = null;
		}
		shownCount = count;
	}

	public void hideSidebar() {
		if (objective != null) {
			ServerScoreboard board = scoreboard();
			if (board.getObjective(OBJECTIVE) == objective) {
				board.removeObjective(objective);
			}
			objective = null;
		}
		shownCount = 0;
		java.util.Arrays.fill(shown, null);
	}

	// ------------------------------------------------------------------ boss bars

	public void showProgress(List<ServerPlayer> players) {
		if (progressBar == null) {
			progressBar = new ServerBossEvent(UUID.randomUUID(), Messages.generatingProgress(0),
				BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
			progressBar.setProgress(0.0F);
		}
		for (ServerPlayer player : players) {
			progressBar.addPlayer(player);
		}
	}

	public void setProgress(int percent) {
		if (progressBar != null) {
			progressBar.setProgress(Math.max(0, Math.min(100, percent)) / 100.0F);
			progressBar.setName(Messages.generatingProgress(percent));
		}
	}

	public void hideProgress() {
		if (progressBar != null) {
			progressBar.removeAllPlayers();
			progressBar = null;
		}
	}

	public void showTimeBar(List<ServerPlayer> players) {
		if (timeBar == null) {
			timeBar = new ServerBossEvent(UUID.randomUUID(), Messages.bossBarTimeLeft(0),
				BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);
		}
		for (ServerPlayer player : players) {
			timeBar.addPlayer(player);
		}
	}

	public void setTimeLeft(long secondsLeft, long totalSeconds) {
		if (timeBar != null) {
			timeBar.setName(Messages.bossBarTimeLeft(secondsLeft));
			timeBar.setProgress(totalSeconds <= 0 ? 0.0F : Math.max(0.0F, Math.min(1.0F, (float) secondsLeft / totalSeconds)));
		}
	}

	public void hideTimeBar() {
		if (timeBar != null) {
			timeBar.removeAllPlayers();
			timeBar = null;
		}
	}

	/** Add a (re)joining player to whatever bars are active. */
	public void addToBars(ServerPlayer player) {
		if (progressBar != null) progressBar.addPlayer(player);
		if (timeBar != null) timeBar.addPlayer(player);
	}

	public void removeFromBars(ServerPlayer player) {
		if (progressBar != null) progressBar.removePlayer(player);
		if (timeBar != null) timeBar.removePlayer(player);
	}
}
