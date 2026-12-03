package net.reysen.manhunt.logic;

import java.util.List;
import java.util.UUID;

/**
 * Compass update decisions. Changing the compass target makes the client replay the hand swap
 * animation, so the target is only resent when the change is visible: the direction moved by more than
 * about one and a half degrees, the target switched dimension, or it appeared or disappeared.
 */
public final class CompassMath {
	/** moved * RATIO >= distance, so roughly 1.4 degrees of angle change. */
	private static final double RATIO = 40.0;
	private static final double ALWAYS_SQ = 16.0 * 16.0;

	private CompassMath() {
	}

	/**
	 * @param hadTarget  the compass currently points somewhere
	 * @param hasTarget  the compass should point somewhere (same dimension as the holder)
	 * @param movedSq    squared horizontal distance between the old and the new target position
	 * @param distanceSq squared horizontal distance between the holder and the new target position
	 */
	public static boolean needsUpdate(boolean hadTarget, boolean hasTarget, double movedSq, double distanceSq) {
		if (hadTarget != hasTarget) return true;
		if (!hasTarget) return false;
		if (movedSq < 1.0) return false;
		if (movedSq >= ALWAYS_SQ) return true;
		return movedSq * RATIO * RATIO >= distanceSq;
	}

	/** The runner after {@code current} in {@code online} order, wrapping around. Null if nobody is online. */
	public static UUID nextTarget(List<UUID> online, UUID current) {
		if (online.isEmpty()) return null;
		int index = current == null ? -1 : online.indexOf(current);
		return online.get((index + 1) % online.size());
	}
}
