package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

final class FriendRowButton extends StyledButton {
	private final String name;
	private final String status;
	private final boolean connected;
	private final boolean selected;

	FriendRowButton(int x, int y, int width, int height, String name, String status,
			boolean connected, boolean selected, OnPress choose) {
		super(x, y, width, height, Component.literal(name + " — " + status), choose);
		this.name = name;
		this.status = status;
		this.connected = connected;
		this.selected = selected;
	}

	@Override
	void drawButton(CompatGraphics g) {
		Font font = Minecraft.getInstance().font;
		int x = getX(), y = getY(), h = getHeight();
		if (selected || isHovered() || isFocused()) {
			g.roundedFill(x, y, x + getWidth(), y + h, safeRadiusMedium(), selected ? surfaceHover() : surfaceSecondary());
		}
		if (selected) g.fill(x, y + 4, x + 2, y + h - 4, accent());
		drawIdentity(g, font, name, status, connected, x + 5, y + h / 2, getWidth() - 8, 18);
	}

	static void drawIdentity(CompatGraphics g, Font font, String name, String status, boolean connected,
			int x, int centerY, int width, int size) {
		var connection = Minecraft.getInstance().getConnection();
		var info = connection == null ? null : connection.getPlayerInfoIgnoreCase(name);
		int y = centerY - size / 2;
		if (info != null) {
			g.face(info, x, y, size);
		} else {
			g.roundedFill(x, y, x + size, y + size, safeRadiusMedium(), surfaceHover());
			g.centeredText(font, name.isEmpty() ? "?" : name.substring(0, 1), x + size / 2, centerY - 4, accentSoft());
		}
		if (connected) g.roundedFill(x + size - 4, y + size - 4, x + size + 2, y + size + 2, 3, online());
		int available = width - size - 8;
		g.text(font, font.plainSubstrByWidth(name, available), x + size + 8, centerY - 10, text());
		g.text(font, font.plainSubstrByWidth(status, available), x + size + 8, centerY + 1,
				connected ? online() : textMuted());
	}

	static String presence(boolean connected, String lastSeen) {
		if (connected) return "В сети";
		if (lastSeen.isBlank() || lastSeen.equalsIgnoreCase("нет данных") || lastSeen.equalsIgnoreCase("онлайн")) {
			return "Не в сети";
		}
		return "Был в сети: " + lastSeen;
	}
}
