package net.reysen.manhunt.logic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompassHoldersTest {
	private static List<UUID> hunters(int n) {
		List<UUID> list = new ArrayList<>();
		for (int i = 0; i < n; i++) list.add(UUID.randomUUID());
		return list;
	}

	@Test
	void allHuntersWhenSettingIsZero() {
		List<UUID> hunters = hunters(4);
		assertEquals(new LinkedHashSet<>(hunters), CompassHolders.select(hunters, 0, Set.of(), false, new Random(1)));
	}

	@Test
	void randomSubsetOfRequestedSize() {
		List<UUID> hunters = hunters(5);
		Set<UUID> holders = CompassHolders.select(hunters, 2, Set.of(), false, new Random(7));
		assertEquals(2, holders.size());
		assertTrue(hunters.containsAll(holders));
	}

	@Test
	void handPickedComeFirst() {
		List<UUID> hunters = hunters(5);
		UUID picked = hunters.get(3);
		for (int seed = 0; seed < 20; seed++) {
			Set<UUID> holders = CompassHolders.select(hunters, 2, Set.of(picked), true, new Random(seed));
			assertEquals(2, holders.size());
			assertTrue(holders.contains(picked));
		}
	}

	@Test
	void handPickIgnoredInRandomMode() {
		List<UUID> hunters = hunters(6);
		UUID picked = hunters.get(0);
		boolean missing = false;
		for (int seed = 0; seed < 40; seed++) {
			if (!CompassHolders.select(hunters, 1, Set.of(picked), false, new Random(seed)).contains(picked)) missing = true;
		}
		assertTrue(missing);
	}

	@Test
	void tooManyHandPickedAreTrimmed() {
		List<UUID> hunters = hunters(4);
		Set<UUID> holders = CompassHolders.select(hunters, 2, new LinkedHashSet<>(hunters), true, new Random(1));
		assertEquals(2, holders.size());
	}

	@Test
	void rebalanceReplacesDisconnectedHolder() {
		List<UUID> hunters = hunters(3);
		Set<UUID> holders = new LinkedHashSet<>(List.of(hunters.get(0)));
		List<UUID> online = List.of(hunters.get(1), hunters.get(2));
		Set<UUID> next = CompassHolders.rebalance(holders, online, 1, new Random(2));
		assertEquals(1, next.size());
		assertFalse(next.contains(hunters.get(0)));
		assertTrue(online.containsAll(next));
	}

	@Test
	void rebalanceKeepsExistingHolders() {
		List<UUID> hunters = hunters(4);
		Set<UUID> holders = new LinkedHashSet<>(List.of(hunters.get(0), hunters.get(1)));
		Set<UUID> next = CompassHolders.rebalance(holders, hunters, 2, new Random(2));
		assertEquals(holders, next);
	}

	@Test
	void rebalanceWithNoOneOnlineIsEmpty() {
		Set<UUID> holders = new LinkedHashSet<>(hunters(2));
		assertTrue(CompassHolders.rebalance(holders, List.of(), 0, new Random(1)).isEmpty());
	}

	@Test
	void rebalanceAllGivesEveryOnlineHunter() {
		List<UUID> hunters = hunters(3);
		assertEquals(3, CompassHolders.rebalance(Set.of(), hunters, 0, new Random(1)).size());
	}

	@Test
	void compassTargetCyclesThroughRunners() {
		List<UUID> runners = hunters(3);
		assertEquals(runners.get(0), CompassMath.nextTarget(runners, null));
		assertEquals(runners.get(1), CompassMath.nextTarget(runners, runners.get(0)));
		assertEquals(runners.get(0), CompassMath.nextTarget(runners, runners.get(2)));
		assertEquals(runners.get(0), CompassMath.nextTarget(runners, UUID.randomUUID()), "offline target restarts the cycle");
		assertNull(CompassMath.nextTarget(List.of(), null));
	}

	@Test
	void compassUpdatesOnlyWhenVisible() {
		assertTrue(CompassMath.needsUpdate(false, true, 0, 0), "target appeared");
		assertTrue(CompassMath.needsUpdate(true, false, 0, 0), "target left the dimension");
		assertFalse(CompassMath.needsUpdate(false, false, 0, 0));
		assertFalse(CompassMath.needsUpdate(true, true, 0.5, 100), "less than a block");
		assertFalse(CompassMath.needsUpdate(true, true, 2 * 2, 100 * 100), "2 blocks at 100 blocks away is barely visible");
		assertTrue(CompassMath.needsUpdate(true, true, 3 * 3, 100 * 100), "3 blocks at 100 blocks away is");
		assertTrue(CompassMath.needsUpdate(true, true, 2 * 2, 10 * 10), "close targets update every time they move");
		assertTrue(CompassMath.needsUpdate(true, true, 20 * 20, 5000 * 5000), "big jumps always update");
	}
}
