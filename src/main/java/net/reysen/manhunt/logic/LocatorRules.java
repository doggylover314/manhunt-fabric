package net.reysen.manhunt.logic;

/** Who may see whom on the locator bar during a game. */
public final class LocatorRules {
	private LocatorRules() {
	}

	/**
	 * True if {@code source} must not appear on {@code receiver}'s locator bar.
	 * Runners are hidden from everyone who is not a runner (hunters, spectators, players without a role).
	 * Everyone else follows vanilla rules.
	 *
	 * @param source   role of the player being shown, or null if they have no role
	 * @param receiver role of the player looking, or null if they have no role
	 */
	public static boolean hides(Role source, Role receiver) {
		return source == Role.RUNNER && receiver != Role.RUNNER;
	}
}
