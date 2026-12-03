package net.reysen.manhunt.logic;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WinRulesTest {
	@Test
	void eachGoalOnlyAcceptsItsOwnEvent() {
		assertEquals(Optional.of(Winner.RUNNERS), WinRules.evaluate(Goal.KILL_DRAGON, WinRules.Event.DRAGON_KILLED));
		assertEquals(Optional.empty(), WinRules.evaluate(Goal.KILL_DRAGON, WinRules.Event.RUNNER_ENTERED_END));
		assertEquals(Optional.of(Winner.RUNNERS), WinRules.evaluate(Goal.ENTER_END, WinRules.Event.RUNNER_ENTERED_END));
		assertEquals(Optional.empty(), WinRules.evaluate(Goal.ENTER_END, WinRules.Event.DRAGON_KILLED));
		assertEquals(Optional.of(Winner.RUNNERS), WinRules.evaluate(Goal.SURVIVE, WinRules.Event.TIME_LIMIT_REACHED));
		assertEquals(Optional.empty(), WinRules.evaluate(Goal.SURVIVE, WinRules.Event.GOAL_ITEM_OBTAINED));
		assertEquals(Optional.of(Winner.RUNNERS), WinRules.evaluate(Goal.OBTAIN_ITEM, WinRules.Event.GOAL_ITEM_OBTAINED));
		assertEquals(Optional.empty(), WinRules.evaluate(Goal.OBTAIN_ITEM, WinRules.Event.TIME_LIMIT_REACHED));
	}

	@Test
	void huntersWinOnLastLifeOrOfflineRunnersWhateverTheGoal() {
		for (Goal goal : Goal.values()) {
			assertEquals(Optional.of(Winner.HUNTERS), WinRules.evaluate(goal, WinRules.Event.RUNNER_OUT_OF_LIVES));
			assertEquals(Optional.of(Winner.HUNTERS), WinRules.evaluate(goal, WinRules.Event.RUNNERS_OFFLINE_TOO_LONG));
		}
	}

	@Test
	void livesNeverGoNegative() {
		assertEquals(2, WinRules.livesAfterDeath(3));
		assertEquals(0, WinRules.livesAfterDeath(1));
		assertEquals(0, WinRules.livesAfterDeath(0));
	}

	@Test
	void offlineLimitIsFiveMinutes() {
		assertFalse(WinRules.runnersOfflineTooLong(299));
		assertTrue(WinRules.runnersOfflineTooLong(300));
	}

	@Test
	void timeLimit() {
		assertFalse(WinRules.timeLimitReached(59 * 60 + 59, 60));
		assertTrue(WinRules.timeLimitReached(60 * 60, 60));
	}

	@Test
	void glowPulseSchedule() {
		assertFalse(WinRules.glowStartsAt(0, 5));
		assertFalse(WinRules.glowStartsAt(299, 5));
		assertTrue(WinRules.glowStartsAt(300, 5));
		assertTrue(WinRules.glowStartsAt(600, 5));
		assertTrue(WinRules.glowStartsAt(60, 1));
	}

	@Test
	void locatorBarHidesRunnersFromNonRunners() {
		assertTrue(LocatorRules.hides(Role.RUNNER, Role.HUNTER));
		assertTrue(LocatorRules.hides(Role.RUNNER, Role.SPECTATOR));
		assertTrue(LocatorRules.hides(Role.RUNNER, null));
		assertFalse(LocatorRules.hides(Role.RUNNER, Role.RUNNER), "runners see their teammates");
		assertFalse(LocatorRules.hides(Role.HUNTER, Role.HUNTER), "hunters see each other");
		assertFalse(LocatorRules.hides(Role.HUNTER, Role.RUNNER));
		assertFalse(LocatorRules.hides(null, Role.HUNTER));
	}
}
