package ru.gasada.cndlchatplus;

import java.util.regex.Pattern;

public final class ChatTabClassifier {
	private static final Pattern COMPACT_DISCORD = Pattern.compile("^(?:\\[\\d{2}:\\d{2}]\\s*)?\\(d\\)(?=[^»]+»)");
	// как hardcoded "(!)" в ChatChannelDetector: распространённые маркеры локального чата
	private static final String LOCAL_MARKERS = "(л),[л],〈л〉,‹л›";

	private final VanillaBoxRuntime runtime;

	public ChatTabClassifier(VanillaBoxRuntime runtime) {
		this.runtime = runtime;
	}

	public ChatTab classify(String displayed, boolean fromGame) {
		VanillaBoxSnapshot snapshot = runtime.activeSnapshot().orElse(null);
		CompiledParserSettings parsers = snapshot == null ? null : snapshot.compiledParsers();
		String normalized = ChatTextNormalizer.normalizeForMatching(displayed);
		if (snapshot != null && parsers != null) {
			// Копия компонента после оформления чата может потерять связь с оригиналом.
			DiscordMessageParser discord = new DiscordMessageParser(parsers);
			if (discord.parse(normalized).discordMessage() || isCompactDiscord(normalized, discord)) {
				return ChatTab.DISCORD;
			}
			// Маркеры важнее типа пакета: серверы могут слать чат системными сообщениями
			ChatTab tab = switch (new ChatChannelDetector(snapshot, parsers).detect(displayed, displayed)) {
				case GLOBAL -> ChatTab.GLOBAL;
				case CLAN -> ChatTab.CLAN;
				case PRIVATE -> ChatTab.PRIVATE;
				default -> null;
			};
			if (tab != null) {
				return tab;
			}
		}
		for (String marker : LOCAL_MARKERS.split(",")) {
			if (normalized.contains(marker)) {
				return ChatTab.LOCAL;
			}
		}
		return fromGame ? ChatTab.SYSTEM : ChatTab.LOCAL;
	}

	private static boolean isCompactDiscord(String normalized, DiscordMessageParser discord) {
		if (!normalized.contains("(d)")) return false;
		String text = ChatMessageTextSanitizer.stripSyntheticLabels(normalized).trim();
		var marker = COMPACT_DISCORD.matcher(text);
		return marker.find() && discord.parse("(discord)" + text.substring(marker.end())).discordMessage();
	}
}
