package ru.gasada.cndlchatplus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.TextColor;

public final class ResponderConfig {
	public static final int MIN_FRIEND_HUD_LIMIT = 1;
	public static final int MAX_FRIEND_HUD_LIMIT = 15;
	public static final int DEFAULT_FRIEND_HUD_LIMIT = 15;
	public static final int MIN_CHAT_HISTORY_LIMIT = 100;
	public static final int MAX_CHAT_HISTORY_LIMIT = 49152;
	public static final int DEFAULT_CHAT_HISTORY_LIMIT = 9000;
	public static final int MAX_CHAT_ALERT_RULES = 100;
	public static final int MAX_CHAT_ALERT_NAME_LENGTH = 64;
	public static final int MAX_CHAT_ALERT_PATTERN_LENGTH = 256;
	public static final int MAX_CUSTOM_CHAT_TABS = 32;
	public static final int MAX_CUSTOM_CHAT_TAB_ID_LENGTH = 64;
	public static final int MAX_CUSTOM_CHAT_TAB_NAME_LENGTH = 64;
	public static final int MAX_CUSTOM_CHAT_TAB_PREFIX_LENGTH = 128;
	public static final int MIN_CHAT_TAB_TEXT_SCALE_PERCENT = 50;
	public static final int MAX_CHAT_TAB_TEXT_SCALE_PERCENT = 200;

	public Integer storageVersion;
	public boolean enabled = true;
	public Boolean discordChatEnabled = true;
	public List<String> discordMutedPlayers = new ArrayList<>();
	public List<String> mutedWords = new ArrayList<>();
	public List<String> friends = new ArrayList<>();
	public Map<String, String> friendLastSeen = new LinkedHashMap<>();
	public Boolean friendHudEnabled = true;
	public Integer friendHudLimit = DEFAULT_FRIEND_HUD_LIMIT;
	public Boolean friendSoundEnabled = true;
	public Boolean clanLookupEnabled = true;
	public Boolean marriageGuiEnabled = true;
	public Boolean teleportRequestSoundEnabled = true;
	public TeleportAutoAcceptMode teleportAutoAcceptMode = TeleportAutoAcceptMode.OFF;
	public List<String> teleportAutoAcceptFriends = new ArrayList<>();
	public List<PeriodicMessageConfig> periodicMessages = new ArrayList<>();
	public Boolean periodicEnabled;
	public String periodicMessage;
	public Integer periodicIntervalMinutes;
	public List<ReplyRule> rules = new ArrayList<>();
	public String globalPrefix = "!";
	public String clanReplyPrefix = "/.";
	public String privateReplyCommand = "/r";
	public String globalMarkers = "(!),[g],[global],[глобальный],глобальный чат";
	public String clanMarkers = "(клан),<клан>,〈клан〉,‹клан›";
	public String privateMarkers = "[pm],[лс],личное сообщение,шепчет,->,→";
	public Boolean chatHistoryEnabled = true;
	public Boolean chatHistoryPersist = true;
	public Integer chatHistoryLimit = DEFAULT_CHAT_HISTORY_LIMIT;
	public Boolean chatTabsEnabled = true;
	/** Legacy preset retained for existing JSON; chatTabTextScalePercent takes precedence. */
	public ChatTabTextSize chatTabTextSize = ChatTabTextSize.NORMAL;
	public Integer chatTabTextScalePercent = 100;
	public List<CustomChatTab> customChatTabs = new ArrayList<>(List.of(CustomChatTab.defaultVoice()));
	public List<String> chatTabOrder = new ArrayList<>();
	public List<String> hiddenBuiltInTabs = new ArrayList<>();
	public Boolean chatTimestampsEnabled = true;
	public ChatFormatting chatTimestampColor = ChatFormatting.GRAY;
	public Boolean chatSearchEnabled = true;
	public Boolean chatContextMenuEnabled = true;
	public Boolean chatDuplicateCollapseEnabled = true;
	public boolean whitenBlackNames = true;
	public boolean clanChatSound;
	public boolean voiceChatSound;
	Set<String> pinnedDialogs = new LinkedHashSet<>();
	Map<String, HudLayout> hudLayouts = new LinkedHashMap<>();
	public Boolean chatAlertsEnabled = true;
	public List<ChatAlertRule> chatAlertRules = new ArrayList<>();
	public List<ChatBind> chatBinds = new ArrayList<>(List.of(
			new ChatBind(PlatformInput.KEY_F7, "claimfly"),
			new ChatBind(PlatformInput.KEY_BACKSLASH, "enderchest")));

	public static ResponderConfig defaults() {
		ResponderConfig config = new ResponderConfig();
		config.rules.add(new ReplyRule("Всем привет", "привет", ChatChannel.AUTO));
		config.periodicMessages.add(new PeriodicMessageConfig());
		return config;
	}

	void applyGlobalSettingsFrom(ResponderConfig source) {
		discordChatEnabled = source.discordChatEnabled;
		friendHudEnabled = source.friendHudEnabled;
		friendHudLimit = source.friendHudLimit;
		friendSoundEnabled = source.friendSoundEnabled;
		clanLookupEnabled = source.clanLookupEnabled;
		marriageGuiEnabled = source.marriageGuiEnabled;
		teleportRequestSoundEnabled = source.teleportRequestSoundEnabled;
		chatHistoryEnabled = source.chatHistoryEnabled;
		chatHistoryPersist = source.chatHistoryPersist;
		chatHistoryLimit = source.chatHistoryLimit;
		chatTabsEnabled = source.chatTabsEnabled;
		chatTabTextSize = source.chatTabTextSize;
		chatTabTextScalePercent = source.chatTabTextScalePercent;
		customChatTabs = source.customChatTabs.stream().map(CustomChatTab::copy).toList();
		chatTabOrder = List.copyOf(source.chatTabOrder);
		hiddenBuiltInTabs = List.copyOf(source.hiddenBuiltInTabs);
		chatTimestampsEnabled = source.chatTimestampsEnabled;
		chatTimestampColor = source.chatTimestampColor;
		chatSearchEnabled = source.chatSearchEnabled;
		chatContextMenuEnabled = source.chatContextMenuEnabled;
		chatDuplicateCollapseEnabled = source.chatDuplicateCollapseEnabled;
		whitenBlackNames = source.whitenBlackNames;
		clanChatSound = source.clanChatSound;
		voiceChatSound = source.voiceChatSound;
		pinnedDialogs = new LinkedHashSet<>(source.pinnedDialogs);
		hudLayouts = new LinkedHashMap<>(source.hudLayouts);
		chatAlertsEnabled = source.chatAlertsEnabled;
		chatAlertRules = source.chatAlertRules.stream().map(ChatAlertRule::copy).toList();
		chatBinds = source.chatBinds.stream().map(ChatBind::copy).toList();
	}

	public void sanitize() {
		if (pinnedDialogs == null) pinnedDialogs = new LinkedHashSet<>();
		if (hudLayouts == null) hudLayouts = new LinkedHashMap<>();
		pinnedDialogs.removeIf(java.util.Objects::isNull);
		hudLayouts.values().removeIf(java.util.Objects::isNull);
		if (discordChatEnabled == null) {
			discordChatEnabled = true;
		}
		if (discordMutedPlayers == null) {
			discordMutedPlayers = new ArrayList<>();
		}
		if (mutedWords == null) {
			mutedWords = new ArrayList<>();
		}
		if (friends == null) {
			friends = new ArrayList<>();
		}
		if (friendLastSeen == null) {
			friendLastSeen = new LinkedHashMap<>();
		}
		if (friendHudEnabled == null) {
			friendHudEnabled = true;
		}
		if (friendHudLimit == null) {
			friendHudLimit = DEFAULT_FRIEND_HUD_LIMIT;
		}
		friendHudLimit = Math.clamp(friendHudLimit, MIN_FRIEND_HUD_LIMIT, MAX_FRIEND_HUD_LIMIT);
		if (friendSoundEnabled == null) {
			friendSoundEnabled = true;
		}
		if (clanLookupEnabled == null) {
			clanLookupEnabled = true;
		}
		if (marriageGuiEnabled == null) {
			marriageGuiEnabled = true;
		}
		if (teleportRequestSoundEnabled == null) {
			teleportRequestSoundEnabled = true;
		}
		if (teleportAutoAcceptMode == null) {
			teleportAutoAcceptMode = TeleportAutoAcceptMode.OFF;
		}
		if (teleportAutoAcceptFriends == null) {
			teleportAutoAcceptFriends = new ArrayList<>();
		}
		discordMutedPlayers.removeIf(value -> value == null || value.isBlank());
		mutedWords.removeIf(value -> value == null || value.isBlank());
		discordMutedPlayers = distinctIgnoringCase(discordMutedPlayers);
		mutedWords = distinctIgnoringCase(mutedWords);
		friends.removeIf(value -> value == null || value.isBlank());
		friends = distinctIgnoringCase(friends);
		teleportAutoAcceptFriends.removeIf(value -> value == null || value.isBlank());
		teleportAutoAcceptFriends = distinctIgnoringCase(teleportAutoAcceptFriends);
		teleportAutoAcceptFriends.removeIf(selected -> friends.stream()
				.noneMatch(friend -> friend.equalsIgnoreCase(selected)));
		friendLastSeen.entrySet().removeIf(entry -> entry.getKey() == null || entry.getKey().isBlank()
				|| entry.getValue() == null || entry.getValue().isBlank());
		if (globalPrefix == null) {
			globalPrefix = "!";
		}
		if (globalMarkers == null) {
			globalMarkers = "";
		}
		if (!containsMarker(globalMarkers, "(!)")) {
			globalMarkers = globalMarkers.isBlank() ? "(!)" : "(!)," + globalMarkers;
		}
		if (clanMarkers == null) {
			clanMarkers = "";
		}
		if (privateMarkers == null) {
			privateMarkers = "";
		}
		if (chatHistoryEnabled == null) {
			chatHistoryEnabled = true;
		}
		if (chatHistoryPersist == null) {
			chatHistoryPersist = true;
		}
		if (chatHistoryLimit == null) {
			chatHistoryLimit = DEFAULT_CHAT_HISTORY_LIMIT;
		}
		chatHistoryLimit = Math.clamp(chatHistoryLimit, MIN_CHAT_HISTORY_LIMIT, MAX_CHAT_HISTORY_LIMIT);
		if (chatTabsEnabled == null) {
			chatTabsEnabled = true;
		}
		if (chatTabTextSize == null) {
			chatTabTextSize = ChatTabTextSize.NORMAL;
		}
		if (chatTabTextScalePercent == null) {
			chatTabTextScalePercent = chatTabTextSize.percent();
		}
		chatTabTextScalePercent = Math.clamp(chatTabTextScalePercent,
				MIN_CHAT_TAB_TEXT_SCALE_PERCENT, MAX_CHAT_TAB_TEXT_SCALE_PERCENT);
		customChatTabs = ChatTabConfigSanitizer.customTabs(customChatTabs);
		hiddenBuiltInTabs = ChatTabConfigSanitizer.hiddenBuiltIns(hiddenBuiltInTabs);
		chatTabOrder = chatTabOrder == null || chatTabOrder.isEmpty() ? new ArrayList<>()
				: ChatTabConfigSanitizer.order(chatTabOrder, customChatTabs);
		if (chatTimestampsEnabled == null) {
			chatTimestampsEnabled = true;
		}
		if (chatTimestampColor == null || TextColor.fromLegacyFormat(chatTimestampColor) == null) {
			chatTimestampColor = ChatFormatting.GRAY;
		}
		if (chatSearchEnabled == null) {
			chatSearchEnabled = true;
		}
		if (chatContextMenuEnabled == null) {
			chatContextMenuEnabled = true;
		}
		if (chatDuplicateCollapseEnabled == null) {
			chatDuplicateCollapseEnabled = true;
		}
		if (chatAlertsEnabled == null) {
			chatAlertsEnabled = true;
		}
		chatAlertRules = sanitizeAlertRules(chatAlertRules);
		chatBinds = sanitizeChatBinds(chatBinds);
	}

	private static List<ChatBind> sanitizeChatBinds(List<ChatBind> source) {
		if (source == null) return new ArrayList<>();
		List<ChatBind> result = new ArrayList<>();
		for (ChatBind bind : source) {
			if (bind == null || bind.keyCode <= 0 || bind.command == null) continue;
			bind.command = bind.command.trim();
			if (bind.command.startsWith("/")) bind.command = bind.command.substring(1).trim();
			if (!bind.command.isBlank()) result.add(bind);
		}
		return result;
	}

	private static List<ChatAlertRule> sanitizeAlertRules(List<ChatAlertRule> source) {
		if (source == null) return new ArrayList<>();
		List<ChatAlertRule> result = new ArrayList<>();
		java.util.Set<String> ids = new java.util.HashSet<>();
		for (ChatAlertRule rule : source) {
			if (rule == null || result.size() >= MAX_CHAT_ALERT_RULES) continue;
			rule.id = rule.id == null ? "" : rule.id.trim();
			if (rule.id.isEmpty() || !ids.add(rule.id)) {
				do rule.id = java.util.UUID.randomUUID().toString(); while (!ids.add(rule.id));
			}
			rule.name = truncate(rule.name == null || rule.name.isBlank() ? "Название" : rule.name.trim(),
					MAX_CHAT_ALERT_NAME_LENGTH);
			rule.pattern = truncate(rule.pattern == null ? "" : rule.pattern.trim(),
					MAX_CHAT_ALERT_PATTERN_LENGTH);
			if (rule.pattern.isEmpty()) continue;
			if (rule.matchType == null) rule.matchType = ChatAlertMatchType.TEXT;
			if (rule.channel == null) rule.channel = ChatAlertChannel.ANY;
			rule.cooldownSeconds = Math.clamp(rule.cooldownSeconds, 0, 3600);
			result.add(rule);
		}
		return result;
	}

	private static String truncate(String value, int maxLength) {
		return value.length() <= maxLength ? value : value.substring(0, maxLength);
	}

	private static boolean containsMarker(String markers, String expected) {
		for (String marker : markers.split(",")) {
			if (marker.trim().equalsIgnoreCase(expected)) {
				return true;
			}
		}
		return false;
	}

	private static List<String> distinctIgnoringCase(List<String> values) {
		List<String> result = new ArrayList<>();
		for (String value : values) {
			String trimmed = value.trim();
			if (result.stream().noneMatch(existing -> existing.equalsIgnoreCase(trimmed))) {
				result.add(trimmed);
			}
		}
		return result;
	}
}
