package ru.gasada.cndlchatplus;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.util.ARGB;
import net.minecraft.network.chat.Component;

final class ScreenChrome {
	static final int HUD_NAME_INDENT = 9;

	private ScreenChrome() {
	}

	static void drawBackground(CompatGraphics graphics, int width, int height) {
		graphics.fill(0, 0, width, height, ThemeTokens.background());
	}

	static void drawPanel(CompatGraphics graphics, int x, int y, int width, int height) {
		drawPanel(graphics, x, y, width, height, ThemeTokens.surface(), ThemeTokens.border());
	}

	static void drawPanel(CompatGraphics graphics, int x, int y, int width, int height,
			int surfaceColor, int borderColor) {
		int border = ThemeTokens.safeBorderWidth();
		graphics.roundedRect(x - border, y - border, x + width + border, y + height + border,
				ThemeTokens.safeRadiusLarge(), border, borderColor, surfaceColor);
	}

	static void drawHudPanel(CompatGraphics g, HudLayout layout, int x, int y, int width, int height,
			int surface, int border) {
		int radius = ThemeTokens.safeRadiusMedium();
		g.roundedFill(x, y, x + width, y + height, radius, layout.tint(surface));
		g.roundedOutline(x, y, x + width, y + height, radius, ThemeTokens.safeBorderWidth(),
				layout.tint(ARGB.srgbLerp(0.55F, surface, border)));
	}

	static void drawHudName(CompatGraphics g, Font font, String name, int x, int y, int status, int text) {
		g.roundedFill(x, y + 2, x + 5, y + 7, 2, status);
		g.text(font, name, x + HUD_NAME_INDENT, y, text);
	}

	static void drawButton(CompatGraphics graphics, Font font, Button button, float highlight) {
		int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
		if (w <= 2 || h <= 2) return;
		graphics.roundedRect(x, y, x + w, y + h, ThemeTokens.safeRadiusSmall(), ThemeTokens.safeBorderWidth(),
				ARGB.srgbLerp(highlight, ThemeTokens.border(), ThemeTokens.borderFocused()),
				ARGB.srgbLerp(highlight, ThemeTokens.surfaceSecondary(), ThemeTokens.surfaceHover()));
		graphics.clip(x + 1, y + 1, x + w - 1, y + h - 1);
		graphics.centeredText(font, button.getMessage(), x + w / 2, y + (h - 8) / 2,
				button.active ? ThemeTokens.text() : ThemeTokens.textMuted());
		graphics.endClip();
	}

	static void drawHeader(CompatGraphics graphics, Font font, Component title, int centerX, int y) {
		int titleY = y + ThemeTokens.safeSpacingLarge() - 16;
		graphics.centeredText(font, title, centerX, titleY, ThemeTokens.text());
		int halfWidth = Math.max(0, font.width(title) / 2 + ThemeTokens.safeSpacingSmall() - 4);
		int underlineY = titleY + ThemeTokens.safeSpacingMedium() + 4;
		graphics.fill(centerX - halfWidth, underlineY, centerX + halfWidth, underlineY + 1, ThemeTokens.accent());
	}
}
