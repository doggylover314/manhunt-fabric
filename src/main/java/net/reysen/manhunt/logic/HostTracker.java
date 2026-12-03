package net.reysen.manhunt.logic;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Keeps track of who is host. The first player to join becomes host; when the host leaves the
 * longest-online remaining player takes over. Join order is kept in insertion order.
 */
public final class HostTracker {
	private final Map<UUID, Long> joinTimes = new LinkedHashMap<>();
	private UUID host;

	/** Record a join. Returns true if this player became host. */
	public boolean onJoin(UUID player, long now) {
		joinTimes.putIfAbsent(player, now);
		if (host == null) {
			host = player;
			return true;
		}
		return false;
	}

	/** Record a leave. Returns the new host if the host changed. */
	public Optional<UUID> onLeave(UUID player) {
		joinTimes.remove(player);
		if (!player.equals(host)) {
			return Optional.empty();
		}
		host = longestOnline();
		return Optional.ofNullable(host);
	}

	public void setHost(UUID player) {
		if (joinTimes.containsKey(player)) {
			host = player;
		}
	}

	public UUID host() {
		return host;
	}

	public boolean isHost(UUID player) {
		return player != null && player.equals(host);
	}

	private UUID longestOnline() {
		UUID best = null;
		long bestTime = Long.MAX_VALUE;
		for (Map.Entry<UUID, Long> entry : joinTimes.entrySet()) {
			if (entry.getValue() < bestTime) {
				bestTime = entry.getValue();
				best = entry.getKey();
			}
		}
		return best;
	}
}
