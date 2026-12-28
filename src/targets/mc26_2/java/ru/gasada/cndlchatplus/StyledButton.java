package ru.gasada.cndlchatplus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

class StyledButton extends Button {
	private long lastFrame;
	private float highlight;

	protected StyledButton(int x, int y, int width, int height, Component message, OnPress onPress) {
		super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
	}

	static Builder create(Component message, OnPress onPress) {
		return new Builder(message, onPress);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		drawButton(new CompatGraphics(graphics));
	}

	void drawButton(CompatGraphics graphics) {
		long now = System.nanoTime();
		float step = lastFrame == 0 ? 0 : (now - lastFrame) / 120_000_000F;
		lastFrame = now;
		boolean highlighted = active && (isHovered() || isFocused());
		highlight = Math.clamp(highlight + (highlighted ? step : -step), 0F, 1F);
		ScreenChrome.drawButton(graphics, Minecraft.getInstance().font, this, highlight);
	}

	static final class Builder {
		private final Component message;
		private final OnPress onPress;
		private Tooltip tooltip;
		private int x;
		private int y;
		private int width = 150;
		private int height = 20;

		Builder(Component message, OnPress onPress) {
			this.message = message;
			this.onPress = onPress;
		}

		Builder bounds(int x, int y, int width, int height) {
			this.x = x;
			this.y = y;
			this.width = width;
			this.height = height;
			return this;
		}

		Builder tooltip(Tooltip tooltip) {
			this.tooltip = tooltip;
			return this;
		}

		StyledButton build() {
			StyledButton button = new StyledButton(x, y, width, height, message, onPress);
			button.setTooltip(tooltip);
			return button;
		}
	}
}
