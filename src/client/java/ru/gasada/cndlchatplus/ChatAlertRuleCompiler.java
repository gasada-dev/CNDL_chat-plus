package ru.gasada.cndlchatplus;

import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class ChatAlertRuleCompiler {
	private static final int REGEX_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.DOTALL;

	public List<CompiledChatAlertRule> compile(List<ChatAlertRule> rules) {
		if (rules == null || rules.isEmpty()) return List.of();
		List<CompiledChatAlertRule> compiled = new ArrayList<>();
		for (ChatAlertRule source : rules) {
			if (source == null || !source.enabled || source.pattern == null || source.pattern.isBlank()) continue;
			try {
				ChatAlertRule rule = source.copy();
				compiled.add(new CompiledChatAlertRule(rule.id, rule.channel,
						rule.hudEnabled, rule.soundEnabled, matcher(rule.matchType, rule.pattern),
						rule.matchType == ChatAlertMatchType.WILDCARD));
			} catch (PatternSyntaxException exception) {
				CndlChatPlusClient.LOGGER.warn("Alert-правило {} пропущено: некорректный regex", source.id);
			}
		}
		return List.copyOf(compiled);
	}

	public String validationError(ChatAlertMatchType type, String pattern) {
		if (pattern == null || pattern.isBlank()) return "Шаблон не может быть пустым";
		if (pattern.trim().length() > ResponderConfig.MAX_CHAT_ALERT_PATTERN_LENGTH) {
			return "Шаблон слишком длинный";
		}
		if (type == ChatAlertMatchType.REGEX) {
			try {
				Pattern.compile(pattern, REGEX_FLAGS);
			} catch (PatternSyntaxException exception) {
				return "Некорректное регулярное выражение";
			}
		}
		return null;
	}

	private Pattern matcher(ChatAlertMatchType type, String source) {
		String regex = switch (type) {
			case TEXT -> Arrays.stream(ChatTextNormalizer.normalizeForMatching(source).split(" "))
					.map(Pattern::quote).collect(Collectors.joining("\\s+"));
			case WILDCARD -> Arrays.stream(source.trim().split("\\*"))
					.filter(part -> !part.isEmpty()).map(part -> "(" + Pattern.quote(part) + ")")
					.collect(Collectors.joining(".*?"));
			case REGEX -> source;
		};
		return Pattern.compile(regex, REGEX_FLAGS);
	}
}
