package ru.gasada.cndlchatplus;

import java.util.BitSet;
import java.util.regex.Pattern;

record CompiledChatAlertRule(String id, ChatAlertChannel channel,
		boolean hudEnabled, boolean soundEnabled, Pattern pattern, boolean wildcard) {
	boolean match(String body, int offset, BitSet highlights) {
		var matcher = pattern.matcher(body);
		boolean found = false;
		while (matcher.find()) {
			found = true;
			if (wildcard) {
				for (int i = 1; i <= matcher.groupCount(); i++) {
					highlights.set(offset + matcher.start(i), offset + matcher.end(i));
				}
			} else {
				highlights.set(offset + matcher.start(), offset + matcher.end());
			}
		}
		return found;
	}
}
