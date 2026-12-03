package net.reysen.manhunt.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Turns the lobby role choices into final game roles. Pure logic, no Minecraft types. */
public final class RoleAssigner {
	private RoleAssigner() {
	}

	/** Result of validating final roles. */
	public enum Problem {
		NONE,
		NO_RUNNER,
		NO_HUNTER
	}

	/**
	 * Final roles for the players in {@code chosen} (iteration order is kept).
	 * In {@link RoleMode#RANDOM} every non-spectator is put in the draw and {@code runnerCount} of them
	 * (clamped to 1..participants-1) become runners, the rest hunters. In the other modes the chosen roles are used as is.
	 */
	public static Map<UUID, Role> assign(Map<UUID, Role> chosen, RoleMode mode, int runnerCount, Random random) {
		Map<UUID, Role> result = new LinkedHashMap<>(chosen);
		if (mode != RoleMode.RANDOM) {
			return result;
		}
		List<UUID> pool = new ArrayList<>();
		for (Map.Entry<UUID, Role> entry : chosen.entrySet()) {
			if (entry.getValue() != Role.SPECTATOR) {
				pool.add(entry.getKey());
			}
		}
		Collections.shuffle(pool, random);
		int runners = Settings.effectiveRunnerCount(runnerCount, pool.size());
		for (int i = 0; i < pool.size(); i++) {
			result.put(pool.get(i), i < runners ? Role.RUNNER : Role.HUNTER);
		}
		return result;
	}

	public static Problem validate(Map<UUID, Role> roles) {
		boolean runner = false;
		boolean hunter = false;
		for (Role role : roles.values()) {
			if (role == Role.RUNNER) runner = true;
			if (role == Role.HUNTER) hunter = true;
		}
		if (!runner) return Problem.NO_RUNNER;
		if (!hunter) return Problem.NO_HUNTER;
		return Problem.NONE;
	}

	/** Whether a non-host player may change their own role. */
	public static boolean canPlayerPick(RoleMode mode, boolean locked) {
		return mode == RoleMode.PLAYERS_PICK && !locked;
	}
}
