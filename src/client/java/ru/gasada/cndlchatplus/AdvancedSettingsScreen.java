package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.stream.IntStream;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

public final class AdvancedSettingsScreen extends CompatScreen {
	private final Screen parent;
	private final ResponderConfig config;
	private final ScreenStatus status = new ScreenStatus();
	private StyledCycleButton<Boolean> marriageGui;
	private StyledCycleButton<Integer> friendHudLimit;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;

	AdvancedSettingsScreen(Screen parent, ResponderConfig config) {
		super(Component.literal("Расширенные настройки"));
		this.parent = parent;
		this.config = config;
	}

	@Override
	protected void init() {
		panelWidth = Math.min(420, width - 24);
		panelHeight = Math.min(224, height - 12);
		panelX = (width - panelWidth) / 2;
		panelY = (height - panelHeight) / 2;
		int left = panelX + 16;
		int usable = panelWidth - 32;
		StyledCycleButton<Boolean> lookup = StyledCycleButton.onOff(
				Boolean.TRUE.equals(config.clanLookupEnabled), left, panelY + 32, usable, FIELD_HEIGHT,
				Component.literal("clan lookup"), (button, value) -> {
					config.clanLookupEnabled = value;
					boolean saved = ConfigManager.saveGlobalSettings(config);
					status.set(saved ? "Настройки сохранены" : "Не удалось сохранить настройки",
							saved ? success() : danger());
				});
		lookup.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
				Component.literal("Разрешить запросы /clan lookup для друзей и профилей")));
		addRenderableWidget(lookup);
		marriageGui = StyledCycleButton.onOff(Boolean.TRUE.equals(config.marriageGuiEnabled),
				left, panelY + 32 + ROW_HEIGHT, usable, FIELD_HEIGHT, Component.literal("Интерфейс брака"),
				(button, value) -> {
					config.marriageGuiEnabled = value;
					boolean saved = ConfigManager.saveGlobalSettings(config);
					status.set(saved ? "Настройки сохранены" : "Не удалось сохранить настройки",
							saved ? success() : danger());
				});
		marriageGui.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
				Component.literal("Показывать HUD брака и открывать меню брака")));
		addRenderableWidget(marriageGui);
		friendHudLimit = StyledCycleButton.of(value -> Component.literal(value.toString()), config.friendHudLimit,
				IntStream.rangeClosed(ResponderConfig.MIN_FRIEND_HUD_LIMIT, ResponderConfig.MAX_FRIEND_HUD_LIMIT)
						.boxed().toList(), left, panelY + 32 + ROW_HEIGHT * 2, usable, FIELD_HEIGHT,
				Component.literal("Лимит друзей в HUD"), (button, value) -> {
					config.friendHudLimit = value;
					boolean saved = ConfigManager.saveGlobalSettings(config);
					status.set(saved ? "Настройки сохранены" : "Не удалось сохранить настройки",
							saved ? success() : danger());
				});
		friendHudLimit.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
				Component.literal("Максимальное число онлайн-друзей в HUD: от 1 до 15")));
		addRenderableWidget(friendHudLimit);
		int half = (usable - 4) / 2;
		addRenderableWidget(StyledCycleButton.onOff(config.clanChatSound, left, panelY + 116, half, FIELD_HEIGHT,
				Component.literal("Звук клана"), (button, value) -> {
					config.clanChatSound = value;
					saveSounds();
				}));
		addRenderableWidget(StyledCycleButton.onOff(config.voiceChatSound, left + half + 4, panelY + 116, half, FIELD_HEIGHT,
				Component.literal("Звук ГС"), (button, value) -> {
					config.voiceChatSound = value;
					saveSounds();
				}));
		addRenderableWidget(StyledButton.create(Component.literal("Редактор HUD"), ignored ->
				ClientUi.setScreen(minecraft, new HudEditorScreen(this, config)))
				.bounds(left, panelY + panelHeight - 30, usable - 88, FIELD_HEIGHT).build());
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(panelX + panelWidth - 96, panelY + panelHeight - 30, 80, FIELD_HEIGHT).build());
	}

	private void saveSounds() {
		boolean saved = ConfigManager.saveGlobalSettings(config);
		status.set(saved ? "Настройки сохранены" : "Не удалось сохранить настройки", saved ? success() : danger());
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (getFocused() == marriageGui && event.isSelection()) {
			marriageGui.playDownSound(minecraft.getSoundManager());
			marriageGui.onClick(new MouseButtonEvent(marriageGui.getX(), marriageGui.getY(),
					new MouseButtonInfo(0, event.modifiers())), false);
			return true;
		}
		if (getFocused() == friendHudLimit && event.isSelection()) {
			friendHudLimit.playDownSound(minecraft.getSoundManager());
			friendHudLimit.onClick(new MouseButtonEvent(friendHudLimit.getX(), friendHudLimit.getY(),
					new MouseButtonInfo(0, event.modifiers())), false);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(graphics, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(graphics, panelX, panelY, panelWidth, panelHeight);
		ScreenChrome.drawHeader(graphics, font, title, width / 2, panelY + 14);
		if (!status.empty()) {
			graphics.centeredText(font, status.text(), width / 2, panelY + panelHeight - 52, status.color());
		}
	}

	@Override
	public void onClose() {
		ClientUi.setScreen(minecraft, parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
