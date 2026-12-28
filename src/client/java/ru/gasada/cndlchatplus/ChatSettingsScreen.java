package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;

final class ChatSettingsScreen extends CompatScreen {
	private enum Section {
		CHAT("Чат", "Сообщения"),
		STYLE("Оформление", "Вид чата"),
		HUD("На экране", "Игроки и HUD"),
		SOUNDS("Звуки", "Уведомления"),
		BINDS("Бинды", "Команды");

		final String label;
		final String heading;

		Section(String label, String heading) {
			this.label = label;
			this.heading = heading;
		}
	}

	private record Option(List<FormattedCharSequence> title, List<FormattedCharSequence> hint,
			Button control, int hintY, int height) { }

	private final Screen parent;
	private final ResponderConfig config;
	private final ScreenStatus status = new ScreenStatus();
	private final List<Option> options = new ArrayList<>();
	private Section section = Section.CHAT;
	private int left;
	private int top;
	private int bottom;
	private int contentX;
	private int contentWidth;
	private int page;
	private int pages;
	private int first;
	private int end;
	private int chatBindPage;
	private ChatBind capturedBind;
	private List<FormattedCharSequence> bindHelp = List.of();

	ChatSettingsScreen(Screen parent, ResponderConfig config) {
		super(Component.literal("Настройки"));
		this.parent = parent;
		this.config = config;
	}

	@Override
	protected void init() {
		left = Math.max(10, (width - 590) / 2);
		top = Math.max(10, (height - 320) / 2);
		bottom = height - top;
		int sidebar = Math.clamp((width - 2 * left) / 4, 88, 132);
		contentX = left + sidebar + 12;
		contentWidth = width - left - 12 - contentX;
		options.clear();
		pages = 1;
		int step = Math.min(30, (bottom - top - 72) / Section.values().length);
		for (Section item : Section.values()) {
			addRenderableWidget(new StyledButton(left + 5, top + 36 + item.ordinal() * step, sidebar - 10,
					step - 2, Component.literal(item.label), ignored -> {
				section = item;
				page = 0;
				capturedBind = null;
				status.clear();
				rebuild();
			}) {
				@Override
				void drawButton(CompatGraphics g) {
					int x = getX(), y = getY();
					boolean current = item == section;
					if (current || isHovered() || isFocused()) {
						g.roundedFill(x, y, x + getWidth(), y + getHeight(), safeRadiusMedium(), surfaceHover());
					}
					if (current) g.fill(x, y + 4, x + 2, y + getHeight() - 4, accent());
					g.text(font, getMessage(), x + 6, y + (getHeight() - 8) / 2, current ? accentSoft() : text());
				}
			});
		}
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(left + 10, bottom - 30, sidebar - 20, FIELD_HEIGHT).build());
		switch (section) {
			case CHAT -> chat();
			case STYLE -> style();
			case HUD -> hud();
			case SOUNDS -> sounds();
			case BINDS -> {
				var instructions = font.split(Component.literal(
						"Введите команду без / и нажмите «Назначить». Сочетание работает при закрытом чате и меню."), contentWidth);
				var capture = font.split(Component.literal("Нажмите сочетание клавиш. Esc отменит назначение."), contentWidth);
				bindHelp = capturedBind == null ? instructions : capture;
				int helpHeight = Math.max(instructions.size(), capture.size()) * 11;
				addChatBinds(contentX, contentWidth, top + 43 + helpHeight, bottom - 44);
				return;
			}
		}
		layoutOptions();
	}

	private void chat() {
		toggle("Вкладки чата", "Разделять сообщения по каналам над чатом.", () -> config.chatTabsEnabled, value -> {
			config.chatTabsEnabled = value;
			if (CndlChatPlusClient.CHAT_TABS != null) {
				if (!value) CndlChatPlusClient.CHAT_TABS.resetRuntimeState();
				CndlChatPlusClient.CHAT_TABS.refresh(minecraft);
			}
		});
		link("Настройка вкладок", "Скрыть каналы, создать вкладку или изменить размер текста.",
				() -> ClientUi.setScreen(minecraft, new ChatTabsScreen(this, config)));
		toggle("Поиск по чату", "Ctrl + F ищет текст в открытой вкладке.", () -> config.chatSearchEnabled, value -> {
			config.chatSearchEnabled = value;
			if (!value && CndlChatPlusClient.CHAT_SEARCH != null) CndlChatPlusClient.CHAT_SEARCH.clear();
		});
		toggle("Меню по ПКМ", "Правый клик по сообщению открывает копирование, заметки и действия с игроком.",
				() -> config.chatContextMenuEnabled, value -> config.chatContextMenuEnabled = value);
		toggle("Чат Discord", "Показывать в игре сообщения из Discord.",
				() -> config.discordChatEnabled, value -> config.discordChatEnabled = value);
	}

	private void style() {
		if (ClientUi.themeScreenAvailable()) {
			link("Темы", "Выбрать цвета и оформление мода.", () -> ClientUi.openThemeScreen(minecraft, this));
		}
		toggle("Время сообщений", "Показывать часы и минуты перед текстом.",
				() -> config.chatTimestampsEnabled, value -> {
			config.chatTimestampsEnabled = value;
			if (!value && CndlChatPlusClient.CHAT_TIMESTAMPS != null) CndlChatPlusClient.CHAT_TIMESTAMPS.resetRuntimeState();
		});
		option("Цвет времени", "Нажимайте, чтобы сменить цвет времени в чате и истории.",
				StyledCycleButton.of(value -> Component.empty().append(Component.literal("■ ").withStyle(value))
						.append(ChatTimestamps.colorName(value)), config.chatTimestampColor,
						Arrays.stream(ChatFormatting.values()).filter(value -> TextColor.fromLegacyFormat(value) != null).toList(),
						0, 0, 92, FIELD_HEIGHT, Component.empty(), (button, value) -> {
							config.chatTimestampColor = value;
							save();
						}));
		toggle("Объединять повторы", "Заменять одинаковые сообщения подряд одной строкой со счётчиком.",
				() -> config.chatDuplicateCollapseEnabled, value -> {
			config.chatDuplicateCollapseEnabled = value;
			if (!value && CndlChatPlusClient.CHAT_DUPLICATES != null) CndlChatPlusClient.CHAT_DUPLICATES.reset();
		});
		toggle("Светлые ники", "Заменять чёрные ники на белые в чате, списке игроков и над персонажами.",
				() -> config.whitenBlackNames, value -> config.whitenBlackNames = value);
	}

	private void hud() {
		toggle("HUD друзей", "Показывать список друзей в сети поверх игры.",
				() -> config.friendHudEnabled, value -> config.friendHudEnabled = value);
		option("Лимит друзей", "Нажимайте, чтобы выбрать от 1 до 15 имён. Список в F8 останется полным.",
				StyledCycleButton.of(value -> Component.literal(value.toString()), config.friendHudLimit,
						IntStream.rangeClosed(ResponderConfig.MIN_FRIEND_HUD_LIMIT, ResponderConfig.MAX_FRIEND_HUD_LIMIT)
								.boxed().toList(), 0, 0, 56, FIELD_HEIGHT, Component.empty(), (button, value) -> {
							config.friendHudLimit = value;
							save();
						}));
		toggle("Интерфейс брака", "Показывать блок брака и его меню. Сведения в профиле останутся доступны.",
				() -> config.marriageGuiEnabled, value -> config.marriageGuiEnabled = value);
		toggle("Клан-поиск", "Разрешить запросы /clan lookup для профилей и времени входа друзей.",
				() -> config.clanLookupEnabled, value -> config.clanLookupEnabled = value);
		link("Редактор HUD", "Переместить блоки на экране, изменить размер и прозрачность.",
				() -> ClientUi.setScreen(minecraft, new HudEditorScreen(this, config)));
	}

	private void sounds() {
		toggle("Вход друга", "Подавать сигнал, когда друг заходит на сервер.",
				() -> config.friendSoundEnabled, value -> config.friendSoundEnabled = value);
		toggle("Запрос телепорта", "Подавать сигнал, если запрос нужно принять вручную.",
				() -> config.teleportRequestSoundEnabled, value -> config.teleportRequestSoundEnabled = value);
		toggle("Чат клана", "Звук при сообщении другого игрока в клановом чате.",
				() -> config.clanChatSound, value -> config.clanChatSound = value);
		toggle("ГС чат", "Звук при сообщении другого игрока с пометкой «Войс».",
				() -> config.voiceChatSound, value -> config.voiceChatSound = value);
		link("Chat Alerts", "Выбрать слова и сообщения для подсветки и звуковых уведомлений.",
				() -> ClientUi.setScreen(minecraft, new ChatAlertsScreen(this, config)));
	}

	private void toggle(String title, String hint, BooleanSupplier enabled, Consumer<Boolean> change) {
		option(title, hint, new StyledButton(0, 0, 57, FIELD_HEIGHT, Component.literal(title), ignored -> {
			change.accept(!enabled.getAsBoolean());
			save();
		}) {
			@Override
			void drawButton(CompatGraphics g) {
				boolean on = enabled.getAsBoolean();
				int x = getX(), y = getY();
				if (isHovered() || isFocused()) g.roundedFill(x, y, x + getWidth(), y + 20, safeRadiusSmall(), surfaceHover());
				g.text(font, on ? "Вкл" : "Выкл", x + 2, y + 6, on ? accentSoft() : textMuted());
				g.roundedFill(x + 30, y + 4, x + 54, y + 16, 6, on ? accent() : border());
				int knob = x + (on ? 44 : 32);
				g.roundedFill(knob, y + 6, knob + 8, y + 14, 4, text());
			}
		});
	}

	private void link(String title, String hint, Runnable open) {
		option(title, hint, StyledButton.create(Component.literal("Открыть"), ignored -> open.run())
				.bounds(0, 0, 57, FIELD_HEIGHT).build());
	}

	private void option(String title, String hint, Button control) {
		int labelWidth = contentWidth - control.getWidth() - 6;
		var name = font.split(Component.literal(title), labelWidth);
		boolean stacked = contentWidth < 300;
		var explanation = font.split(Component.literal(hint), stacked ? contentWidth : labelWidth);
		int hintY = Math.max(stacked ? 22 : 0, name.size() * 11 + 2);
		int rowHeight = Math.max(40, hintY + explanation.size() * 11 + 10);
		options.add(new Option(name, explanation, control, hintY, rowHeight));
	}

	private void layoutOptions() {
		var starts = pageStarts(options.stream().map(Option::height).toList(), bottom - top - 56);
		pages = starts.size();
		page = Math.clamp(page, 0, pages - 1);
		first = starts.get(page);
		end = page + 1 < pages ? starts.get(page + 1) : options.size();
		int y = top + 36;
		for (int i = first; i < end; i++) {
			Option option = options.get(i);
			Button control = option.control();
			control.setX(contentX + contentWidth - control.getWidth());
			control.setY(y + (contentWidth < 300 ? 0 : (option.height() - 30) / 2));
			addRenderableWidget(control);
			y += option.height();
		}
		if (pages > 1) {
			int right = contentX + contentWidth;
			addRenderableWidget(StyledButton.create(Component.literal("<"), ignored -> turn(-1))
					.bounds(right - 80, top + 7, 22, FIELD_HEIGHT).build()).active = page > 0;
			addRenderableWidget(StyledButton.create(Component.literal(">"), ignored -> turn(1))
					.bounds(right - 22, top + 7, 22, FIELD_HEIGHT).build()).active = page + 1 < pages;
		}
	}

	static List<Integer> pageStarts(List<Integer> heights, int available) {
		List<Integer> starts = new ArrayList<>();
		int used = 0;
		for (int i = 0; i < heights.size(); i++) {
			if (i == 0 || used + heights.get(i) > available) {
				starts.add(i);
				used = 0;
			}
			used += heights.get(i);
		}
		return starts;
	}

	private void turn(int change) {
		int target = Math.clamp(page + change, 0, pages - 1);
		if (target != page) {
			page = target;
			rebuild();
		}
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (pages <= 1 || vertical == 0) return super.mouseScrolled(x, y, horizontal, vertical);
		turn(vertical > 0 ? -1 : 1);
		return true;
	}

	private void save() {
		boolean saved = ConfigManager.saveGlobalSettings(config);
		status.set(saved ? "Сохранено" : "Не удалось сохранить", saved ? success() : danger());
	}

	private void addChatBinds(int x, int buttonWidth, int firstY, int controlsY) {
		int pageSize = Math.max(1, (controlsY - firstY - 4) / 25);
		chatBindPage = Pagination.clampPage(chatBindPage, config.chatBinds.size(), pageSize);
		int start = chatBindPage * pageSize;
		int keyWidth = Math.clamp(buttonWidth / 3, 64, 150);
		int commandWidth = buttonWidth - keyWidth - 30;
		for (int row = 0; row < pageSize && start + row < config.chatBinds.size(); row++) {
			ChatBind bind = config.chatBinds.get(start + row);
			int y = firstY + row * 25;
			StyledEditBox command = new StyledEditBox(font, x, y, commandWidth, FIELD_HEIGHT,
					Component.literal("Команда"));
			command.setMaxLength(OutgoingChatService.MAX_OUTGOING_LENGTH);
			command.setValue(bind.command);
			command.setHint(Component.literal("Команда"));
			command.setResponder(value -> {
				bind.command = value;
				persistChatBindIfComplete(bind);
			});
			addRenderableWidget(command);
			String keyLabel = capturedBind == bind ? "Клавиши…" : keyName(bind);
			addRenderableWidget(StyledButton.create(Component.literal(keyLabel), ignored -> {
				capturedBind = bind;
				rebuild();
			}).bounds(x + commandWidth + 4, y, keyWidth, FIELD_HEIGHT)
					.tooltip(Tooltip.create(Component.literal(keyLabel))).build());
			addRenderableWidget(StyledButton.create(Component.literal("×"), ignored -> {
				config.chatBinds.remove(bind);
				if (capturedBind == bind) capturedBind = null;
				persistChatBinds();
				rebuild();
			}).bounds(x + commandWidth + keyWidth + 8, y, 22, FIELD_HEIGHT)
					.tooltip(Tooltip.create(Component.literal("Удалить назначение"))).build());
		}
		Button previous = addRenderableWidget(StyledButton.create(Component.literal("<"), ignored -> {
			capturedBind = null;
			chatBindPage--;
			rebuild();
		}).bounds(x, controlsY, 28, FIELD_HEIGHT).build());
		previous.active = chatBindPage > 0;
		Button next = addRenderableWidget(StyledButton.create(Component.literal(">"), ignored -> {
			capturedBind = null;
			chatBindPage++;
			rebuild();
		}).bounds(x + 32, controlsY, 28, FIELD_HEIGHT).build());
		next.active = chatBindPage < Pagination.maxPage(config.chatBinds.size(), pageSize);
		previous.visible = next.visible = config.chatBinds.size() > pageSize;
		addRenderableWidget(StyledButton.create(Component.literal("Добавить"), ignored -> {
			capturedBind = null;
			config.chatBinds.add(new ChatBind());
			chatBindPage = Pagination.maxPage(config.chatBinds.size(), pageSize);
			rebuild();
		}).bounds(x + buttonWidth - 86, controlsY, 86, FIELD_HEIGHT).build());
	}

	private void persistChatBinds() {
		boolean saved = ConfigManager.saveGlobalSettings(config);
		status.set(saved ? "Бинды сохранены" : "Не удалось сохранить бинды", saved ? success() : danger());
	}

	private void persistChatBindIfComplete(ChatBind bind) {
		if (bind.keyCode > 0 && !bind.command.isBlank()) persistChatBinds();
	}

	private static String keyName(ChatBind bind) {
		return (bind.control ? "Ctrl+" : "") + (bind.shift ? "Shift+" : "")
				+ (bind.alt ? "Alt+" : "") + keyName(bind.keyCode);
	}

	private static String keyName(int keyCode) {
		return keyCode <= 0 ? "Назначить" : PlatformInput.keyName(keyCode);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (getFocused() instanceof StyledCycleButton<?> cycle && event.isSelection()) {
			cycle.playDownSound(minecraft.getSoundManager());
			cycle.onClick(new MouseButtonEvent(cycle.getX(), cycle.getY(),
					new MouseButtonInfo(0, event.modifiers())), false);
			return true;
		}
		if (capturedBind == null) {
			if (pages > 1 && (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN)) {
				turn(event.key() == InputConstants.KEY_PAGEUP ? -1 : 1);
				return true;
			}
			return super.keyPressed(event);
		}
		if (event.key() == PlatformInput.nativeEscape()) {
			capturedBind = null;
			rebuild();
			return true;
		}
		if (!capturedBind.capture(event.key(), event.modifiers())) return true;
		persistChatBindIfComplete(capturedBind);
		capturedBind = null;
		rebuild();
		return true;
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(graphics, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(g, left, top, width - left * 2, bottom - top);
		g.roundedFill(left + 3, top + 3, contentX - 12, bottom - 3, safeRadiusLarge(), surfacePressed());
		g.text(font, title, left + 11, top + 13, text());
		g.text(font, section.heading, contentX, top + 13, accentSoft());
		if (section == Section.BINDS) {
			int y = top + 33;
			for (var line : bindHelp) {
				g.text(font, line, contentX, y, textMuted());
				y += 11;
			}
		} else {
			if (pages > 1) g.centeredText(font, (page + 1) + " / " + pages, contentX + contentWidth - 40, top + 13, textMuted());
			int y = top + 36;
			for (int i = first; i < end; i++) {
				var option = options.get(i);
				int lineY = y + (contentWidth < 300 && option.title().size() == 1 ? 5 : 0);
				for (var line : option.title()) {
					g.text(font, line, contentX, lineY, text());
					lineY += 11;
				}
				lineY = y + option.hintY();
				for (var line : option.hint()) {
					g.text(font, line, contentX, lineY, textMuted());
					lineY += 11;
				}
				y += option.height();
			}
		}
		if (!status.empty()) g.text(font, status.text(), contentX, bottom - 15, status.color());
	}

	@Override
	public void onClose() {
		ClientUi.setScreen(minecraft, parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void rebuild() {
		clearWidgets();
		init();
	}
}
