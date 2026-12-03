package net.reysen.manhunt.logic;

import java.util.OptionalLong;

/** Seed text handling, same rules as the vanilla "Create World" screen. */
public final class Seeds {
	private Seeds() {
	}

	/**
	 * Mirrors {@code net.minecraft.world.level.levelgen.WorldOptions#parseSeed}: blank means random,
	 * a valid long is used as is, any other text uses {@link String#hashCode()}.
	 */
	public static OptionalLong parse(String text) {
		if (text == null) return OptionalLong.empty();
		String trimmed = text.trim();
		if (trimmed.isEmpty()) return OptionalLong.empty();
		try {
			return OptionalLong.of(Long.parseLong(trimmed));
		} catch (NumberFormatException e) {
			return OptionalLong.of(trimmed.hashCode());
		}
	}
}
