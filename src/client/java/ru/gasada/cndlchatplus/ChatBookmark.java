package ru.gasada.cndlchatplus;

public record ChatBookmark(String id, long savedAtMillis, Long messageTimestampMillis,
		String channel, String sender, String text, long deletedAt) {
	public ChatBookmark(String id, long savedAtMillis, Long messageTimestampMillis, String channel, String sender, String text) {
		this(id, savedAtMillis, messageTimestampMillis, channel, sender, text, 0);
	}

	ChatBookmark withDeletion(long time) {
		return new ChatBookmark(id, savedAtMillis, messageTimestampMillis, channel, sender, text, time);
	}
}
