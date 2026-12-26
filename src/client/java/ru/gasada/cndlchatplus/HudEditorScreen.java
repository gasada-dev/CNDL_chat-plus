package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.LinkedHashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import ru.gasada.cndlchatplus.HudLayout.Element;

final class HudEditorScreen extends CompatScreen {
	private final Screen parent;
	private final ResponderConfig config;
	private final Map<String, HudLayout> edits;
	private Element selected = Element.FRIENDS;
	private HudLayout.Drag drag;
	private int panel;
	private String error = "";

	HudEditorScreen(Screen parent, ResponderConfig config) {
		super(Component.literal("Редактор HUD"));
		this.parent = parent;
		this.config = config;
		edits = new LinkedHashMap<>(config.hudLayouts);
	}

	private HudLayout layout(Element element) {
		return edits.getOrDefault(element.name(), HudLayout.DEFAULT);
	}

	private void button(String text, int x, int y, int w, Runnable action) {
		addRenderableWidget(StyledButton.create(Component.literal(text), ignored -> action.run())
				.bounds(x, y, w, 18).build());
	}

	private int toolbarY() {
		return switch (panel) {
			case 1 -> height - 60;
			case 2 -> 2;
			default -> height / 2 - 29;
		};
	}

	@Override
	protected void init() {
		int x = width / 2 - 150;
		int y = toolbarY() + 15;
		endDrag();
		button("−", x, y, 20, () -> adjust(-10, 0));
		button("+", x + 122, y, 20, () -> adjust(10, 0));
		button("−", x + 152, y, 20, () -> adjust(0, -10));
		button("+", x + 280, y, 20, () -> adjust(0, 10));
		button("Сбросить всё", x + 74, y + 20, 82, edits::clear);
		button(panel == 1 ? "Панель ↑" : "Панель ↓", x, y + 20, 72, () -> {
			panel = (panel + 1) % 3;
			clearWidgets();
			init();
		});
		button("Отмена", x + 158, y + 20, 55, this::onClose);
		button("Сохранить", x + 215, y + 20, 85, this::save);
	}

	private void adjust(int scale, int opacity) {
		HudLayout old = layout(selected);
		edits.put(selected.name(), new HudLayout(old.x(), old.y(), old.scale() + scale, old.opacity() + opacity));
	}

	private void save() {
		Map<String, HudLayout> before = config.hudLayouts;
		config.hudLayouts = new LinkedHashMap<>(edits);
		if (ConfigManager.saveGlobalSettings(config)) onClose();
		else {
			config.hudLayouts = before;
			error = "Не удалось сохранить HUD";
		}
	}

	private HudLayout.Frame preview(Element element) {
		int x = element == Element.TELEPORT ? (width - element.width) / 2 : width - element.width - 5;
		int y = switch (element) {
			case FRIENDS -> height - element.height - 5;
			case MARRIAGE -> height - element.height - 10 - Element.FRIENDS.height;
			case TELEPORT, ALERTS -> 8;
		};
		return layout(element).frame(width, height, x, y, element.width, element.height);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) return true;
		if (Math.abs(event.x() - width / 2) <= 153 && event.y() >= toolbarY() && event.y() < toolbarY() + 56) return true;
		for (int i = 0; i < Element.values().length; i++) {
			Element element = Element.values()[(selected.ordinal() + i) % Element.values().length];
			drag = layout(element).grab(element, preview(element), event);
			if (drag == null) continue;
			selected = element;
			setDragging(true);
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (drag == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseDragged(event, dx, dy);
		moveTo((int) event.x(), (int) event.y());
		return true;
	}

	private void moveTo(int mouseX, int mouseY) {
		HudLayout next = drag.moveTo(mouseX, mouseY, width, height);
		if (!next.equals(layout(selected))) edits.put(selected.name(), next);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (drag == null || event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseReleased(event);
		moveTo((int) event.x(), (int) event.y());
		endDrag();
		return true;
	}

	private void endDrag() {
		drag = null;
		setDragging(false);
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		if (drag != null) {
			if (PlatformInput.leftMouseDown(minecraft)) moveTo(mouseX, mouseY);
			else endDrag();
		}
		g.fill(0, 0, width, height, 0x88000000);
		for (int x = 0; x < width; x += 20) g.fill(x, 0, x + 1, height, 0x28ffffff);
		for (int y = 0; y < height; y += 20) g.fill(0, y, width, y + 1, 0x28ffffff);
		for (Element element : Element.values()) if (element != selected) draw(g, element);
		draw(g, selected);
		HudLayout current = layout(selected);
		int y = toolbarY();
		g.fill(width / 2 - 153, y, width / 2 + 153, y + 56, 0xee14191f);
		String label = selected.label + "  •  Выберите и перетащите блок мышью";
		g.centeredText(font, "Масштаб " + current.scale() + "%", width / 2 - 79, y + 20, text());
		g.centeredText(font, "Видимость " + current.opacity() + "%", width / 2 + 76, y + 20, text());
		g.centeredText(font, error.isEmpty() ? label : error, width / 2, y + 3, error.isEmpty() ? text() : danger());
	}

	private void draw(CompatGraphics g, Element element) {
		HudLayout.Frame frame = preview(element);
		HudLayout layout = layout(element);
		frame.push(g);
		g.fill(frame.left(), frame.top(), frame.left() + element.width, frame.top() + element.height, layout.tint(hudSurface()));
		g.outline(frame.left(), frame.top(), element.width, element.height, element == selected ? accent() : border());
		g.centeredText(font, element.label, frame.left() + element.width / 2, frame.top() + (element.height - 9) / 2,
				layout.tint(element == Element.ALERTS ? success() : text()));
		g.popPose();
	}

	@Override public void onClose() { ClientUi.setScreen(minecraft, parent); }
	@Override public boolean isPauseScreen() { return false; }
}
