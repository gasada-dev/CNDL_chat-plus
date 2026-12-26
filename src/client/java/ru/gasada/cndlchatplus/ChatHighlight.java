package ru.gasada.cndlchatplus;

import java.util.BitSet;
import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ChatHighlight {
	private static Component pending;
	private static ChatAlertDecision decision = ChatAlertDecision.none();

	private ChatHighlight() { }

	static void mark(Component message, ChatAlertDecision match) {
		pending = match.triggered() ? message : null;
		decision = match;
	}

	public static Component apply(Component original, Component displayed) {
		if (pending != original) return displayed;
		ChatAlertDecision match = decision;
		mark(null, ChatAlertDecision.none());
		return style(displayed, match);
	}

	static Component style(Component component, ChatAlertDecision match) {
		BitSet bits = match.highlights();
		if (bits.isEmpty()) return component;
		return segments(component, ChatMessageTextSanitizer.originalPositions(component.getString(), bits));
	}

	static Component segments(Component component, BitSet bits) {
		if (bits.isEmpty()) return component;
		MutableComponent copy = Component.empty();
		int[] cursor = {0};
		component.visit((style, text) -> {
			int base = cursor[0];
			int end = base + text.length();
			while (cursor[0] < end) {
				int start = cursor[0];
				boolean hit = bits.get(start);
				int next = hit ? bits.nextClearBit(start) : bits.nextSetBit(start);
				cursor[0] = next < 0 ? end : Math.min(next, end);
				copy.append(Component.literal(text.substring(start - base, cursor[0] - base))
						.setStyle(hit ? style.withColor(ChatFormatting.GREEN).withBold(true) : style));
			}
			return Optional.empty();
		}, Style.EMPTY);
		return copy;
	}
}
