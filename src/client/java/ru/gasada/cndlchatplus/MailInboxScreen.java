package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class MailInboxScreen extends CompatScreen {
	private record Line(int y, int color, FormattedCharSequence value) { }
	private record Reply(int y, StyledButton button) { }

	private final MailScreen parent;
	private final MailInbox inbox = new MailInbox(now());
	private final List<Line> lines = new ArrayList<>();
	private final List<Reply> replies = new ArrayList<>();
	private int left;
	private int top;
	private int inner;
	private int viewport;
	private int scroll;
	private int contentHeight;

	MailInboxScreen(MailScreen parent) {
		super(Component.literal("Входящие"));
		this.parent = parent;
	}

	private static long now() {
		return System.nanoTime() / 1_000_000;
	}

	@Override
	protected void init() {
		inner = Math.min(396, width - 48);
		viewport = Math.min(280, height - 76);
		left = (width - inner) / 2;
		top = (height - viewport - 52) / 2;
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(left + inner - 56, top + 8, 56, FIELD_HEIGHT).build());
		lines.clear();
		replies.clear();
		contentHeight = 0;
		layoutLetters();
	}

	boolean receive(Component message) {
		if (!parent.current() || !inbox.accept(message.getString(), now())) return false;
		layoutLetters();
		return true;
	}

	private void layoutLetters() {
		var letters = inbox.letters();
		int buttonWidth = font.width("Ответить") + 16;
		for (int i = replies.size(); i < letters.size(); i++) {
			var letter = letters.get(i);
			var button = StyledButton.create(Component.literal("Ответить"), ignored -> {
				if (parent.current() && letter.canReply()) {
					ClientUi.setScreen(minecraft, new MailScreen(this, letter.sender()));
				}
			}).bounds(left + inner - 8 - buttonWidth, 0, buttonWidth, FIELD_HEIGHT).build();
			button.active = letter.canReply();
			replies.add(new Reply(contentHeight, addRenderableWidget(button)));
			int header = contentHeight;
			contentHeight += 5;
			append(letter.sender() + "  ·  " + letter.date(), accentSoft(), inner - buttonWidth - 16);
			contentHeight = Math.max(header + FIELD_HEIGHT, contentHeight) + 4;
			append(letter.body(), text(), inner - 8);
			contentHeight += 10;
		}
		scroll = Math.min(scroll, maxScroll());
		positionReplies();
	}

	private void positionReplies() {
		for (var reply : replies) {
			int y = reply.y() - scroll;
			reply.button().setY(top + 38 + y);
			reply.button().visible = y >= 0 && y + FIELD_HEIGHT <= viewport;
		}
	}

	private void append(String value, int color, int width) {
		for (var part : font.split(Component.literal(value), width)) {
			lines.add(new Line(contentHeight, color, part));
			contentHeight += 11;
		}
	}

	private int maxScroll() {
		return Math.max(0, contentHeight - viewport);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		scroll = Math.clamp(scroll - (int) Math.signum(vertical) * 33, 0, maxScroll());
		positionReplies();
		return true;
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(g, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(g, left - 12, top, inner + 24, viewport + 52);
		g.text(font, "Входящие", left, top + 14, text());
		int start = top + 38;
		if (!parent.current()) {
			for (var reply : replies) reply.button().visible = false;
			g.text(font, "Подключение изменилось", left, start, danger());
			return;
		}
		if (lines.isEmpty()) {
			g.textWithWordWrap(font, Component.literal(inbox.status(now())), left, start, inner, textMuted());
			return;
		}
		g.text(font, inbox.status(now()), left + 75, top + 14, textMuted());
		g.clip(left, start, left + inner, start + viewport);
		for (var line : lines) {
			int y = line.y() - scroll;
			if (y + 10 > 0 && y < viewport) g.text(font, line.value(), left, start + y, line.color());
		}
		g.endClip();
		if (maxScroll() > 0) {
			int thumb = Math.max(8, viewport * viewport / contentHeight);
			int y = start + (viewport - thumb) * scroll / maxScroll();
			g.fill(left + inner - 2, y, left + inner, y + thumb, accent());
		}
	}

	@Override
	public void onClose() {
		ClientUi.setScreen(minecraft, parent.current() ? parent : null);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
