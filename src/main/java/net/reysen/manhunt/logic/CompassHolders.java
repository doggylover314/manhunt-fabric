package net.reysen.manhunt.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Decides which hunters carry a tracking compass. Pure logic, no Minecraft types. */
public final class CompassHolders {
	private CompassHolders() {
	}

	/**
	 * Initial holders at game start.
	 *
	 * @param hunters     all hunters in the game
	 * @param setting     {@link Settings#compassHolders} (0 = all)
	 * @param handPicked  hunters the host hand-picked in the GUI
	 * @param useHandPick whether hand-picked hunters take priority over the random draw
	 */
	public static Set<UUID> select(List<UUID> hunters, int setting, Collection<UUID> handPicked, boolean useHandPick, Random random) {
		int target = Settings.effectiveCompassHolders(setting, hunters.size());
		Set<UUID> result = new LinkedHashSet<>();
		if (target >= hunters.size()) {
			result.addAll(hunters);
			return result;
		}
		if (useHandPick) {
			for (UUID id : hunters) {
				if (result.size() >= target) break;
				if (handPicked.contains(id)) result.add(id);
			}
		}
		fill(result, hunters, target, random);
		return result;
	}

	/**
	 * Keep the holder set in line with who is online: offline holders lose the compass and online hunters
	 * without one are promoted at random until the target is met again.
	 *
	 * @return the new holder set (a fresh set, the input is not modified)
	 */
	public static Set<UUID> rebalance(Set<UUID> holders, List<UUID> onlineHunters, int setting, Random random) {
		Set<UUID> result = new LinkedHashSet<>();
		for (UUID id : holders) {
			if (onlineHunters.contains(id)) result.add(id);
		}
		int target = Settings.effectiveCompassHolders(setting, onlineHunters.size());
		if (result.size() > target) {
			List<UUID> trimmed = new ArrayList<>(result).subList(0, target);
			return new LinkedHashSet<>(trimmed);
		}
		fill(result, onlineHunters, target, random);
		return result;
	}

	private static void fill(Set<UUID> result, List<UUID> candidates, int target, Random random) {
		if (result.size() >= target) return;
		List<UUID> pool = new ArrayList<>();
		for (UUID id : candidates) {
			if (!result.contains(id)) pool.add(id);
		}
		Collections.shuffle(pool, random);
		for (UUID id : pool) {
			if (result.size() >= target) break;
			result.add(id);
		}
	}
}
