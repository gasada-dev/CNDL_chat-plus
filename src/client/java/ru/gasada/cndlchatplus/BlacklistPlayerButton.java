package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class BlacklistPlayerButton extends StyledButton {
	BlacklistPlayerButton(BlacklistLayout layout, int index, OnPress select) {
		super(layout.left(), layout.listY(false) + index * 22, layout.column(), FIELD_HEIGHT, Component.empty(), select);
	}

	@Override
	void drawButton(CompatGraphics g) {
		var client = Minecraft.getInstance();
		var connection = client.getConnection();
		var info = connection == null ? null : connection.getPlayerInfoIgnoreCase(getMessage().getString());
		int x = getX(), y = getY();
		boolean highlighted = isHovered() || isFocused();
		if (highlighted) g.roundedFill(x, y, x + getWidth(), y + getHeight(), safeRadiusSmall(), surfaceHover());
		if (info != null) g.face(info, x + 4, y + 3, 14);
		g.text(client.font, getMessage(), x + 23, y + 6, highlighted ? accentSoft() : text());
	}
}
