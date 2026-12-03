package net.reysen.manhunt.logic;

/** How roles are assigned before a game. */
public enum RoleMode {
	/** Only the host (or an admin) assigns roles. */
	HOST_ASSIGNS,
	/** Players pick their own role; the host can override and lock. */
	PLAYERS_PICK,
	/** A fixed number of runners is drawn at random from the non-spectators when the game starts. */
	RANDOM
}
