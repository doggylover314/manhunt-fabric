package net.reysen.manhunt.logic;

import java.util.Optional;

/** Which events end the game and who wins. Pure logic, no Minecraft types. */
public final class WinRules {
	/** All runners offline for this long (in seconds) ends the game in favour of the hunters. */
	public static final int RUNNERS_OFFLINE_LIMIT_SECONDS = 5 * 60;

	private WinRules() {
	}

	public enum Event {
		DRAGON_KILLED,
		RUNNER_ENTERED_END,
		TIME_LIMIT_REACHED,
		GOAL_ITEM_OBTAINED,
		RUNNER_OUT_OF_LIVES,
		RUNNERS_OFFLINE_TOO_LONG
	}

	/** The winner for {@code event} under {@code goal}, or empty if the event does not end the game. */
	public static Optional<Winner> evaluate(Goal goal, Event event) {
		return switch (event) {
			case DRAGON_KILLED -> goal == Goal.KILL_DRAGON ? Optional.of(Winner.RUNNERS) : Optional.empty();
			case RUNNER_ENTERED_END -> goal == Goal.ENTER_END ? Optional.of(Winner.RUNNERS) : Optional.empty();
			case TIME_LIMIT_REACHED -> goal == Goal.SURVIVE ? Optional.of(Winner.RUNNERS) : Optional.empty();
			case GOAL_ITEM_OBTAINED -> goal == Goal.OBTAIN_ITEM ? Optional.of(Winner.RUNNERS) : Optional.empty();
			case RUNNER_OUT_OF_LIVES, RUNNERS_OFFLINE_TOO_LONG -> Optional.of(Winner.HUNTERS);
		};
	}

	/** Lives left after a runner death. Never negative. */
	public static int livesAfterDeath(int livesBefore) {
		return Math.max(0, livesBefore - 1);
	}

	/** True once every runner has been offline for the full limit. */
	public static boolean runnersOfflineTooLong(int secondsAllRunnersOffline) {
		return secondsAllRunnersOffline >= RUNNERS_OFFLINE_LIMIT_SECONDS;
	}

	/** True when the survive timer has run out. */
	public static boolean timeLimitReached(long elapsedSeconds, int limitMinutes) {
		return elapsedSeconds >= limitMinutes * 60L;
	}

	/** Glow pulse schedule: true on the second a pulse should start (never at second 0). */
	public static boolean glowStartsAt(long elapsedSeconds, int intervalMinutes) {
		long interval = intervalMinutes * 60L;
		return interval > 0 && elapsedSeconds > 0 && elapsedSeconds % interval == 0;
	}
}
