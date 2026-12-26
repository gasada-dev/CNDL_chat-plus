package ru.gasada.cndlchatplus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public final class ChatAlertHud {
	static final long NOTICE_MILLIS = 4_000L;
	private static final int MAX_NOTICES = 3;
	private static final int MAX_TEXT_LENGTH = 180;
	private final LongSupplier clock;
	private final Runnable soundPlayer;
	private volatile List<Notice> notices = List.of();
	private int pendingSounds;

	public ChatAlertHud() {
		this(System::currentTimeMillis, () -> Minecraft.getInstance().getSoundManager().play(
				SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.0F, 0.75F)));
	}

	ChatAlertHud(LongSupplier clock, Runnable soundPlayer) {
		this.clock = clock;
		this.soundPlayer = soundPlayer;
	}

	public void handle(ChatAlertDecision decision, String message) {
		handle(decision, message, false);
	}

	void handle(ChatAlertDecision decision, String message, boolean channelSound) {
		if (channelSound || decision.soundEnabled()) pendingSounds++;
		if (!decision.triggered()) return;
		if (!decision.hudEnabled()) return;
		String sanitized = ChatMessageTextSanitizer.stripSyntheticLabels(message);
		String text = sanitized.trim();
		int start = sanitized.indexOf(text);
		boolean truncated = text.length() > MAX_TEXT_LENGTH;
		if (truncated) text = text.substring(0, MAX_TEXT_LENGTH - 3);
		Component label = ChatHighlight.segments(Component.literal(text),
				decision.highlights().get(start, start + text.length()));
		if (truncated) label = label.copy().append("...");
		List<Notice> updated = new ArrayList<>(notices);
		updated.add(new Notice(label, clock.getAsLong() + NOTICE_MILLIS));
		if (updated.size() > MAX_NOTICES) updated.removeFirst();
		notices = List.copyOf(updated);
	}

	public void tick(Minecraft minecraft) {
		tickRuntime(minecraft.getConnection() != null);
	}

	void tickRuntime(boolean connected) {
		if (!connected) {
			resetRuntimeState();
			return;
		}
		long now = clock.getAsLong();
		notices = notices.stream().filter(notice -> notice.expiresAt() > now).toList();
		for (int count = pendingSounds; count > 0; count--) soundPlayer.run();
		pendingSounds = 0;
	}

	List<String> noticeTexts() {
		return notices.stream().map(notice -> notice.label().getString()).toList();
	}

	public void resetRuntimeState() {
		notices = List.of();
		pendingSounds = 0;
	}

	public void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(CndlChatPlusClient.MOD_ID, "chat_alerts"),
				(graphics, deltaTracker) -> render(new CompatGraphics(graphics), notices));
	}

	private void render(CompatGraphics graphics, List<Notice> snapshot) {
		if (!CndlChatPlusClient.CONNECTION_GATE.active() || snapshot.isEmpty()) return;
		Font font = Minecraft.getInstance().font;
		int maxWidth = Math.max(40, Math.min(360, graphics.guiWidth() - 10));
		int y = 8;
		for (Notice notice : snapshot) {
			var wrapped = font.split(notice.label(), maxWidth - 12);
			if (wrapped.isEmpty()) continue;
			var label = wrapped.getFirst();
			int width = font.width(label) + 12;
			int x = graphics.guiWidth() - width - 5;
			HudLayout layout = HudLayout.Element.ALERTS.layout();
			layout.frame(graphics.guiWidth(), graphics.guiHeight(), x, 8, width, snapshot.size() * 21 - 3).push(graphics);
			graphics.fill(x, y, x + width, y + 18, layout.tint(ThemeTokens.noticeSurface()));
			graphics.outline(x, y, width, 18, layout.tint(ThemeTokens.accent()));
			graphics.text(font, label, x + 6, y + 5, layout.tint(ThemeTokens.text()));
			graphics.popPose();
			y += 21;
		}
	}

	record Notice(Component label, long expiresAt) {
	}
}
