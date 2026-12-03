package net.reysen.manhunt.logic;

/** A player's role in a manhunt game. */
public enum Role {
	RUNNER,
	HUNTER,
	SPECTATOR;

	/** Next role in the GUI cycle Runner, Hunter, Spectator. */
	public Role next() {
		return values()[(ordinal() + 1) % values().length];
	}

	/** Previous role in the GUI cycle. */
	public Role previous() {
		return values()[(ordinal() + values().length - 1) % values().length];
	}
}
