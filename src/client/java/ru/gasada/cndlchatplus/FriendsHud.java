package ru.gasada.cndlchatplus;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public final class FriendsHud {
	private final VanillaBoxRuntime runtime;
	private final FriendPresenceTracker tracker = new FriendPresenceTracker();
	private volatile FriendHudSnapshot snapshot = FriendHudSnapshot.empty();
	private int lastRenderedWidth;

	public FriendsHud(VanillaBoxRuntime runtime) {
		this.runtime = runtime;
	}

	public void resetRuntimeState() {
		tracker.reset();
		snapshot = FriendHudSnapshot.empty();
		lastRenderedWidth = 0;
	}

	public void tick(Minecraft minecraft) {
		if (minecraft.getConnection() == null) {
			resetRuntimeState();
			return;
		}
		Set<String> onlinePlayers = new HashSet<>();
		minecraft.getConnection().getListedOnlinePlayers().forEach(info ->
				onlinePlayers.add(info.getProfile().name()));
		snapshot = tracker.update(runtime.activeSnapshot().orElse(null), onlinePlayers,
				minecraft.getConnection(), System.currentTimeMillis(),
				Boolean.TRUE.equals(CndlChatPlusClient.CONFIG.friendHudEnabled),
				Boolean.TRUE.equals(CndlChatPlusClient.CONFIG.friendSoundEnabled));
		if (snapshot.playSound()) {
			minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
					SoundEvents.PLAYER_LEVELUP, 1.0F, 0.75F));
		}
	}

	public void register() {
		HudElementRegistry.addLast(
				Identifier.fromNamespaceAndPath(CndlChatPlusClient.MOD_ID, "online_friends"),
				(graphics, deltaTracker) -> render(new CompatGraphics(graphics), snapshot));
	}

	private void render(CompatGraphics graphics, FriendHudSnapshot snapshot) {
		lastRenderedWidth = 0;
		if (!CndlChatPlusClient.CONNECTION_GATE.active()
				|| !snapshot.hudEnabled() || snapshot.onlineFriends().isEmpty()) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		Font font = minecraft.font;
		List<String> allOnline = snapshot.onlineFriends();
		List<String> online = displayedOnlineFriends(snapshot, CndlChatPlusClient.CONFIG.friendHudLimit);
		String title = "Друзья онлайн: " + allOnline.size();
		int contentWidth = font.width(title);
		for (String friend : online) {
			contentWidth = Math.max(contentWidth, font.width("● " + friend));
		}

		int boxWidth = contentWidth + 12;
		lastRenderedWidth = boxWidth;
		int boxHeight = 8 + (online.size() + 1) * 11;
		int x = graphics.guiWidth() - boxWidth - 5;
		int y = graphics.guiHeight() - boxHeight - 5;
		HudLayout layout = HudLayout.Element.FRIENDS.layout();
		int totalHeight = occupiedHeight(snapshot, CndlChatPlusClient.CONFIG.friendHudLimit) - 5;
		int totalWidth = boxWidth;
		for (String notice : snapshot.notices()) {
			totalWidth = Math.max(totalWidth, Math.round(font.width(notice + " в сети!") * 1.15F) + 16);
		}
		layout.frame(graphics.guiWidth(), graphics.guiHeight(), graphics.guiWidth() - totalWidth - 5,
				graphics.guiHeight() - totalHeight - 5, totalWidth, totalHeight).push(graphics);
		graphics.fill(x, y, x + boxWidth, y + boxHeight, layout.tint(ThemeTokens.hudSurface()));
		graphics.outline(x, y, boxWidth, boxHeight, layout.tint(ThemeTokens.border()));
		graphics.text(font, title, x + 6, y + 4, layout.tint(ThemeTokens.text()));
		for (int index = 0; index < online.size(); index++) {
			graphics.text(font, "● " + online.get(index), x + 6, y + 15 + index * 11, layout.tint(ThemeTokens.online()));
		}

		int noticeY = y - 5;
		float noticeScale = 1.15F;
		List<String> notices = snapshot.notices();
		for (int index = notices.size() - 1; index >= 0; index--) {
			String notice = notices.get(index) + " в сети!";
			int noticeWidth = Math.round(font.width(notice) * noticeScale) + 16;
			noticeY -= 20;
			int noticeX = graphics.guiWidth() - noticeWidth - 5;
			graphics.fill(noticeX, noticeY, noticeX + noticeWidth, noticeY + 18, layout.tint(ThemeTokens.noticeSurface()));
			graphics.outline(noticeX, noticeY, noticeWidth, 18, layout.tint(ThemeTokens.accent()));
			graphics.pushPose();
			graphics.translatePose(noticeX + 8, noticeY + 4);
			graphics.scalePose(noticeScale);
			graphics.text(font, notice, 0, 0, layout.tint(ThemeTokens.online()));
			graphics.popPose();
		}
		graphics.popPose();
	}

	int occupiedHeight() {
		HudLayout layout = HudLayout.Element.FRIENDS.layout();
		if (layout.x() >= 0) return 0;
		return Math.round(occupiedHeight(snapshot, CndlChatPlusClient.CONFIG.friendHudLimit) * layout.scale() / 100f);
	}

	int renderedWidth() {
		return lastRenderedWidth;
	}

	static List<String> displayedOnlineFriends(FriendHudSnapshot snapshot, int limit) {
		List<String> online = snapshot.onlineFriends();
		return online.subList(0, Math.min(limit, online.size()));
	}

	static int occupiedHeight(FriendHudSnapshot snapshot, int limit) {
		if (!snapshot.hudEnabled() || snapshot.onlineFriends().isEmpty()) return 0;
		int displayed = displayedOnlineFriends(snapshot, limit).size();
		int boxHeight = 8 + (displayed + 1) * 11;
		return snapshot.notices().isEmpty() ? boxHeight + 5
				: boxHeight + 10 + snapshot.notices().size() * 20;
	}
}
