package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

final class ChatHighlightTest {
	@Test
	void stylesOnlyTheMatchedCopyIncludingNestedColorsWithoutLosingActions() {
		var original = Component.literal("[Steve head]Steve » те").append(Component.literal("кст ещё")
				.withStyle(style -> style.withColor(ChatFormatting.RED).withInsertion("test")));
		var rule = new ChatAlertRule();
		rule.pattern = "текст";
		var alerts = new ChatAlertService(() -> true, List.of(rule));
		var match = alerts.handle(original.getString(), ChatTab.LOCAL,
				CompiledParserSettings.compile(ParserSettings.vanillaBoxDefaults()));
		ChatHighlight.mark(original, match);
		var unrelated = original.copy();
		assertSame(unrelated, ChatHighlight.apply(unrelated, unrelated));
		var styled = ChatHighlight.apply(original, original);
		assertEquals(original.getString(), styled.getString());
		var parts = styled.getSiblings();
		assertEquals(List.of("[Steve head]Steve » ", "те", "кст", " ещё"), parts.stream().map(Component::getString).toList());
		assertFalse(parts.getFirst().getStyle().isBold());
		assertTrue(parts.get(1).getStyle().isBold());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED), parts.getLast().getStyle().getColor());
		assertFalse(parts.getLast().getStyle().isBold());
		var child = parts.get(2).getStyle();
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), child.getColor());
		assertTrue(child.isBold());
		assertEquals("test", child.getInsertion());
		assertFalse(original.getSiblings().getFirst().getStyle().isBold());
		assertSame(original, ChatHighlight.apply(original, original));
	}
}
