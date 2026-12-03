package net.reysen.manhunt.logic;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

class SettingsTest {
	@Test
	void defaultsMatchSpec() {
		Settings s = new Settings();
		assertEquals(RoleMode.HOST_ASSIGNS, s.roleMode);
		assertEquals(1, s.randomRunnerCount);
		assertEquals(Goal.KILL_DRAGON, s.goal);
		assertEquals(60, s.timeLimitMinutes);
		assertEquals("minecraft:blaze_rod", s.goalItem);
		assertEquals(true, s.compassEnabled);
		assertEquals(Settings.COMPASS_HOLDERS_ALL, s.compassHolders);
		assertEquals(false, s.compassHandPicked);
		assertEquals(1, s.runnerLives);
		assertEquals(true, s.runnerKeepInventory);
		assertEquals(10, s.hunterRespawnSeconds);
		assertEquals(30, s.headStartSeconds);
		assertEquals(false, s.glowEnabled);
		assertEquals(GameDifficulty.NORMAL, s.difficulty);
		assertEquals("", s.seed);
	}

	@Test
	void settersClampToRanges() {
		Settings s = new Settings();
		s.setTimeLimitMinutes(1);
		assertEquals(5, s.timeLimitMinutes);
		s.setTimeLimitMinutes(999);
		assertEquals(240, s.timeLimitMinutes);
		s.setTimeLimitMinutes(63);
		assertEquals(60, s.timeLimitMinutes, "snapped to the step of 5");
		s.setRunnerLives(0);
		assertEquals(1, s.runnerLives);
		s.setRunnerLives(11);
		assertEquals(10, s.runnerLives);
		s.setHunterRespawnSeconds(-5);
		assertEquals(0, s.hunterRespawnSeconds);
		s.setHunterRespawnSeconds(121);
		assertEquals(120, s.hunterRespawnSeconds);
		s.setHeadStartSeconds(301);
		assertEquals(300, s.headStartSeconds);
		s.setHeadStartSeconds(17);
		assertEquals(15, s.headStartSeconds);
		s.setGlowIntervalMinutes(0);
		assertEquals(1, s.glowIntervalMinutes);
		s.setGlowIntervalMinutes(31);
		assertEquals(30, s.glowIntervalMinutes);
		s.setGlowDurationSeconds(2);
		assertEquals(3, s.glowDurationSeconds);
		s.setGlowDurationSeconds(31);
		assertEquals(30, s.glowDurationSeconds);
		s.setCompassHolders(-3);
		assertEquals(0, s.compassHolders);
		s.setRandomRunnerCount(0);
		assertEquals(1, s.randomRunnerCount);
	}

	@Test
	void stepMovesAndClamps() {
		assertEquals(65, Settings.step(60, 5, 240, 5, 30, 1, false));
		assertEquals(55, Settings.step(60, 5, 240, 5, 30, -1, false));
		assertEquals(90, Settings.step(60, 5, 240, 5, 30, 1, true));
		assertEquals(30, Settings.step(60, 5, 240, 5, 30, -1, true));
		assertEquals(240, Settings.step(230, 5, 240, 5, 30, 1, true));
		assertEquals(5, Settings.step(10, 5, 240, 5, 30, -1, true));
		assertEquals(Integer.MAX_VALUE, Settings.step(Integer.MAX_VALUE, 0, Integer.MAX_VALUE, 1, 5, 1, true), "no overflow");
	}

	@Test
	void effectiveCountsDependOnPlayers() {
		assertEquals(0, Settings.effectiveRunnerCount(1, 1), "a single player cannot be split");
		assertEquals(1, Settings.effectiveRunnerCount(1, 2));
		assertEquals(3, Settings.effectiveRunnerCount(5, 4), "capped at players - 1");
		assertEquals(1, Settings.effectiveRunnerCount(0, 4));
		assertEquals(4, Settings.effectiveCompassHolders(0, 4), "0 means all hunters");
		assertEquals(2, Settings.effectiveCompassHolders(2, 4));
		assertEquals(3, Settings.effectiveCompassHolders(9, 3));
	}

	@Test
	void sanitizeRepairsBrokenFile() {
		Settings s = new Settings();
		s.roleMode = null;
		s.goal = null;
		s.difficulty = null;
		s.goalItem = " ";
		s.timeLimitMinutes = -20;
		s.runnerLives = 99;
		s.seed = "   ";
		s.sanitize();
		assertEquals(RoleMode.HOST_ASSIGNS, s.roleMode);
		assertEquals(Goal.KILL_DRAGON, s.goal);
		assertEquals(GameDifficulty.NORMAL, s.difficulty);
		assertEquals(Settings.DEFAULT_GOAL_ITEM, s.goalItem);
		assertEquals(5, s.timeLimitMinutes);
		assertEquals(10, s.runnerLives);
		assertEquals("", s.seed);
	}

	@Test
	void seedIsTrimmedAndLimited() {
		Settings s = new Settings();
		s.setSeed("  hello  ");
		assertEquals("hello", s.seed);
		s.setSeed("x".repeat(100));
		assertEquals(Settings.SEED_MAX_LENGTH, s.seed.length());
	}

	@Test
	void copyIsIndependent() {
		Settings s = new Settings();
		s.runnerLives = 4;
		Settings c = s.copy();
		assertNotSame(s, c);
		c.runnerLives = 7;
		assertEquals(4, s.runnerLives);
		assertEquals(7, c.runnerLives);
	}
}
