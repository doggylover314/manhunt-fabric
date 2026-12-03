package net.reysen.manhunt.logic;

public final class TimeFormat {
	private TimeFormat() {
	}

	/** {@code m:ss} below an hour, {@code h:mm:ss} above. Negative input is treated as zero. */
	public static String clock(long totalSeconds) {
		long s = Math.max(0, totalSeconds);
		long hours = s / 3600;
		long minutes = (s % 3600) / 60;
		long seconds = s % 60;
		if (hours > 0) {
			return hours + ":" + two(minutes) + ":" + two(seconds);
		}
		return minutes + ":" + two(seconds);
	}

	private static String two(long value) {
		return value < 10 ? "0" + value : Long.toString(value);
	}
}
