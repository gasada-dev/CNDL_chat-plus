package ru.gasada.cndlchatplus;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;

record HudLayout(int x, int y, int scale, int opacity) {
	static final HudLayout DEFAULT = new HudLayout(-1, -1, 100, 100);

	enum Element {
		FRIENDS("Друзья", 94, 41), MARRIAGE("Брак", 94, 30),
		ALERTS("Chat Alerts", 105, 18), TELEPORT("Запрос ТП", 112, 20);

		final String label;
		final int width;
		final int height;

		Element(String label, int width, int height) {
			this.label = label;
			this.width = width;
			this.height = height;
		}

		HudLayout layout() {
			return CndlChatPlusClient.CONFIG.hudLayouts.getOrDefault(name(), DEFAULT);
		}
	}

	HudLayout {
		x = Math.clamp(x, -1, 1000);
		y = Math.clamp(y, -1, 1000);
		scale = Math.clamp(scale, 50, 200);
		opacity = Math.clamp(opacity, 20, 100);
	}

	int tint(int color) {
		return (color & 0x00ffffff) | ((color >>> 24) * opacity / 100 << 24);
	}

	HudLayout move(int left, int top, int screenWidth, int screenHeight, int width, int height) {
		float factor = scale / 100f;
		return new HudLayout(relative(left, screenWidth - Math.round(width * factor)),
				relative(top, screenHeight - Math.round(height * factor)), scale, opacity);
	}

	private static int relative(int position, int available) {
		if (available <= 0) return 0;
		return Math.round(Math.clamp(position, 0, available) * 1000f / available);
	}

	Frame frame(int screenWidth, int screenHeight, int left, int top, int width, int height) {
		float factor = Math.min(scale / 100f, Math.min((float) screenWidth / width, (float) screenHeight / height));
		int dx = screenWidth - Math.round(width * factor);
		int dy = screenHeight - Math.round(height * factor);
		return new Frame(position(x, left, dx, screenWidth - width),
				position(y, top, dy, screenHeight - height), factor, left, top);
	}

	private static int position(int fraction, int origin, int available, int originalSpace) {
		if (fraction >= 0) return Math.round(available * fraction / 1000f);
		int anchored = origin * 2 == originalSpace || origin * 2 == originalSpace - 1 ? available / 2
				: origin * 2 > originalSpace ? available - (originalSpace - origin) : origin;
		return Math.clamp(anchored, 0, Math.max(0, available));
	}

	record Drag(Element element, Frame frame, int startX, int startY, HudLayout initial) {
		HudLayout moveTo(int mouseX, int mouseY, int width, int height) {
			int dx = mouseX - startX;
			int dy = mouseY - startY;
			if (Math.abs(dx) < 2 && Math.abs(dy) < 2) return initial;
			int left = snap(frame.x() + dx, width - Math.round(element.width * frame.factor()));
			int top = snap(frame.y() + dy, height - Math.round(element.height * frame.factor()));
			return initial.move(left, top, width, height, element.width, element.height);
		}

		private static int snap(int value, int limit) {
			return value >= limit - 4 ? limit : Math.round(value / 5f) * 5;
		}
	}

	Drag grab(Element element, Frame frame, MouseButtonEvent event) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return null;
		double x = event.x() - frame.x();
		double y = event.y() - frame.y();
		if (x < 0 || y < 0 || x >= element.width * frame.factor() || y >= element.height * frame.factor()) return null;
		return new Drag(element, frame, (int) event.x(), (int) event.y(), this);
	}

	record Frame(int x, int y, float factor, int left, int top) {
		void push(CompatGraphics g) {
			g.pushPose();
			g.translatePose(x, y);
			g.scalePose(factor);
			g.translatePose(-left, -top);
		}

		double localX(double mouseX) { return (mouseX - x) / factor + left; }
		double localY(double mouseY) { return (mouseY - y) / factor + top; }
	}
}
