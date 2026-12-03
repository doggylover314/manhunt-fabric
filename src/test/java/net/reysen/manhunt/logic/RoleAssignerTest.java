package net.reysen.manhunt.logic;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleAssignerTest {
	private static Map<UUID, Role> players(Role... roles) {
		Map<UUID, Role> map = new LinkedHashMap<>();
		for (Role role : roles) map.put(UUID.randomUUID(), role);
		return map;
	}

	private static long count(Map<UUID, Role> roles, Role role) {
		return roles.values().stream().filter(r -> r == role).count();
	}

	@Test
	void hostAssignsKeepsChosenRoles() {
		Map<UUID, Role> chosen = players(Role.RUNNER, Role.HUNTER, Role.SPECTATOR);
		assertEquals(chosen, RoleAssigner.assign(chosen, RoleMode.HOST_ASSIGNS, 1, new Random(1)));
		assertEquals(chosen, RoleAssigner.assign(chosen, RoleMode.PLAYERS_PICK, 1, new Random(1)));
	}

	@Test
	void randomDrawsRunnerCountFromNonSpectators() {
		Map<UUID, Role> chosen = players(Role.HUNTER, Role.HUNTER, Role.HUNTER, Role.HUNTER, Role.SPECTATOR);
		for (int seed = 0; seed < 50; seed++) {
			Map<UUID, Role> result = RoleAssigner.assign(chosen, RoleMode.RANDOM, 2, new Random(seed));
			assertEquals(2, count(result, Role.RUNNER));
			assertEquals(2, count(result, Role.HUNTER));
			assertEquals(1, count(result, Role.SPECTATOR), "spectators stay out of the draw");
		}
	}

	@Test
	void randomRunnerCountIsCappedToLeaveAHunter() {
		Map<UUID, Role> chosen = players(Role.HUNTER, Role.RUNNER, Role.HUNTER);
		Map<UUID, Role> result = RoleAssigner.assign(chosen, RoleMode.RANDOM, 10, new Random(3));
		assertEquals(2, count(result, Role.RUNNER));
		assertEquals(1, count(result, Role.HUNTER));
	}

	@Test
	void randomActuallyVaries() {
		Map<UUID, Role> chosen = players(Role.HUNTER, Role.HUNTER, Role.HUNTER, Role.HUNTER);
		java.util.Set<UUID> runners = new java.util.HashSet<>();
		for (int seed = 0; seed < 40; seed++) {
			RoleAssigner.assign(chosen, RoleMode.RANDOM, 1, new Random(seed)).forEach((id, role) -> {
				if (role == Role.RUNNER) runners.add(id);
			});
		}
		assertTrue(runners.size() > 1);
	}

	@Test
	void validationNeedsRunnerAndHunter() {
		assertEquals(RoleAssigner.Problem.NO_RUNNER, RoleAssigner.validate(players(Role.HUNTER, Role.SPECTATOR)));
		assertEquals(RoleAssigner.Problem.NO_HUNTER, RoleAssigner.validate(players(Role.RUNNER, Role.SPECTATOR)));
		assertEquals(RoleAssigner.Problem.NO_RUNNER, RoleAssigner.validate(players()));
		assertEquals(RoleAssigner.Problem.NONE, RoleAssigner.validate(players(Role.RUNNER, Role.HUNTER)));
	}

	@Test
	void onlyPlayersPickUnlockedLetsPlayersChoose() {
		assertTrue(RoleAssigner.canPlayerPick(RoleMode.PLAYERS_PICK, false));
		assertFalse(RoleAssigner.canPlayerPick(RoleMode.PLAYERS_PICK, true));
		assertFalse(RoleAssigner.canPlayerPick(RoleMode.HOST_ASSIGNS, false));
		assertFalse(RoleAssigner.canPlayerPick(RoleMode.RANDOM, false));
	}

	@Test
	void roleCycle() {
		assertEquals(Role.HUNTER, Role.RUNNER.next());
		assertEquals(Role.SPECTATOR, Role.HUNTER.next());
		assertEquals(Role.RUNNER, Role.SPECTATOR.next());
		assertEquals(Role.SPECTATOR, Role.RUNNER.previous());
	}
}
