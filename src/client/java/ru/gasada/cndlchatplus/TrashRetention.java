package ru.gasada.cndlchatplus;

final class TrashRetention {
	static final long WEEK = java.time.Duration.ofDays(7).toMillis();

	private TrashRetention() { }

	static boolean expired(long deletedAt, long now) {
		return deletedAt > 0 && deletedAt <= now - WEEK;
	}
}
