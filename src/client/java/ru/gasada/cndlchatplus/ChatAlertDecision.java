package ru.gasada.cndlchatplus;

import java.util.BitSet;
import java.util.List;

public record ChatAlertDecision(List<String> matchedRuleIds, boolean hudEnabled, boolean soundEnabled, BitSet highlights) {
	private static final ChatAlertDecision NONE = new ChatAlertDecision(List.of(), false, false);

	public ChatAlertDecision(List<String> ids, boolean hud, boolean sound) {
		this(ids, hud, sound, new BitSet());
	}

	@Override
	public BitSet highlights() {
		return (BitSet) highlights.clone();
	}

	public ChatAlertDecision {
		highlights = (BitSet) highlights.clone();
		matchedRuleIds = List.copyOf(matchedRuleIds);
	}

	public static ChatAlertDecision none() {
		return NONE;
	}

	public boolean triggered() {
		return !matchedRuleIds.isEmpty();
	}
}
