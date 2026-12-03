package net.reysen.manhunt.logic;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MiscLogicTest {
	@Test
	void seedsParseLikeVanilla() {
		assertEquals(OptionalLong.empty(), Seeds.parse(""));
		assertEquals(OptionalLong.empty(), Seeds.parse("   "));
		assertEquals(OptionalLong.empty(), Seeds.parse(null));
		assertEquals(OptionalLong.of(12345L), Seeds.parse("12345"));
		assertEquals(OptionalLong.of(-42L), Seeds.parse(" -42 "));
		assertEquals(OptionalLong.of("manhunt".hashCode()), Seeds.parse("manhunt"));
		assertEquals(OptionalLong.of("99999999999999999999".hashCode()), Seeds.parse("99999999999999999999"), "too big for a long");
	}

	@Test
	void seedParsingMatchesMinecraft() {
		for (String text : new String[] {"", "1", "-7", "hello world", "  spaced  ", "9223372036854775808"}) {
			assertEquals(net.minecraft.world.level.levelgen.WorldOptions.parseSeed(text), Seeds.parse(text), text);
		}
	}

	@Test
	void clockFormat() {
		assertEquals("0:00", TimeFormat.clock(0));
		assertEquals("0:07", TimeFormat.clock(7));
		assertEquals("12:34", TimeFormat.clock(12 * 60 + 34));
		assertEquals("1:00:05", TimeFormat.clock(3605));
		assertEquals("0:00", TimeFormat.clock(-5));
	}

	@Test
	void firstJoinerIsHostAndLongestOnlineInherits() {
		HostTracker hosts = new HostTracker();
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		UUID c = UUID.randomUUID();
		assertTrue(hosts.onJoin(a, 10));
		assertFalse(hosts.onJoin(b, 20));
		assertFalse(hosts.onJoin(c, 30));
		assertTrue(hosts.isHost(a));
		assertEquals(Optional.empty(), hosts.onLeave(c), "non-host leaving changes nothing");
		assertEquals(Optional.of(b), hosts.onLeave(a));
		assertTrue(hosts.isHost(b));
		assertTrue(hosts.onLeave(b).isEmpty(), "nobody left");
		assertTrue(hosts.onJoin(c, 40), "next joiner becomes host");
	}

	@Test
	void hostCanBeHandedOverOnlyToOnlinePlayers() {
		HostTracker hosts = new HostTracker();
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		hosts.onJoin(a, 1);
		hosts.onJoin(b, 2);
		hosts.setHost(b);
		assertTrue(hosts.isHost(b));
		hosts.setHost(UUID.randomUUID());
		assertTrue(hosts.isHost(b));
		assertEquals(Optional.of(a), hosts.onLeave(b));
	}

	@Test
	void phases() {
		assertFalse(Phase.LOBBY.hasGameWorlds());
		assertTrue(Phase.ENDED.hasGameWorlds());
		assertTrue(Phase.RUNNING.isInGame());
		assertFalse(Phase.STARTING.isInGame());
	}
}
