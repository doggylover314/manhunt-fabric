package net.reysen.manhunt.logic;

/** Game phases. The only way back to {@link #LOBBY} from {@link #ENDED} is the host's "Back to lobby" action. */
public enum Phase {
	LOBBY,
	STARTING,
	HEADSTART,
	RUNNING,
	ENDED;

	/** True while a game is in progress (worlds exist and roles are fixed). */
	public boolean isInGame() {
		return this == HEADSTART || this == RUNNING;
	}

	/** True whenever game worlds exist (including generation and the finished game). */
	public boolean hasGameWorlds() {
		return this != LOBBY;
	}
}
