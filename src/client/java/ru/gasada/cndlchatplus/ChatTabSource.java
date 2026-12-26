package ru.gasada.cndlchatplus;

import java.util.List;

public enum ChatTabSource {
	GLOBAL("Глобал"),
	LOCAL("Локал"),
	CLAN("Клан"),
	PRIVATE("ЛС"),
	DISCORD("Discord"),
	SYSTEM("Система"),
	VOICE("ГС");

	private static final String VOICE_MARKER = "(войс)";

	private final String displayName;

	ChatTabSource(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}

	static ChatTabSource classify(ChatTab classified, String displayed) {
		if (ChatTextNormalizer.normalizeForMatching(displayed).contains(VOICE_MARKER)) return VOICE;
		return switch (classified) {
			case GLOBAL -> GLOBAL;
			case LOCAL -> LOCAL;
			case CLAN -> CLAN;
			case PRIVATE -> PRIVATE;
			case DISCORD -> DISCORD;
			case SYSTEM -> SYSTEM;
			case ALL -> null;
		};
	}

	static boolean notifyChannel(ResponderConfig config, ChatTab tab, String displayed, String own,
			VanillaBoxSnapshot snapshot) {
		if (snapshot == null || (!config.clanChatSound && !config.voiceChatSound)) return false;
		String text = ChatMessageTextSanitizer.stripDisplayFormatting(ChatMessageTextSanitizer.stripSyntheticLabels(displayed));
		int end = text.indexOf('»');
		if (end < 0) end = text.indexOf(": ");
		if (end < 0) return false;
		String header = text.substring(0, end).strip();
		if (tab == ChatTab.DISCORD) return false;
		ChatChannel channel = new ChatChannelDetector(snapshot, snapshot.compiledParsers()).detect(header, header);
		ChatTabSource source = classify(tab, header);
		if (source == VOICE) {
			if (!config.voiceChatSound || channel == ChatChannel.PRIVATE) return false;
		} else if (!config.clanChatSound || channel != ChatChannel.CLAN) {
			return false;
		}
		String player = header.substring(header.lastIndexOf(' ') + 1);
		return PlayerNameValidator.validate(player).valid() && !player.equalsIgnoreCase(own);
	}

	static List<ChatTabSource> fromLegacyMarker(String marker) {
		return marker != null && ChatTextNormalizer.normalizeForMatching(marker).equals(VOICE_MARKER)
				? List.of(VOICE) : List.of();
	}
}
