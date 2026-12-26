package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class DialogScreen extends CompatScreen {
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
	private final Screen parent;
	private final VanillaBoxConnectionGate.State session = CndlChatPlusClient.CONNECTION_GATE.state();
	private final PrivateDialogs dialogs = CndlChatPlusClient.DIALOGS;
	private final List<Button> rows = new ArrayList<>();
	private final List<FormattedCharSequence> lines = new ArrayList<>();
	private List<PrivateDialogs.Line> history = List.of();
	private int wrapped;
	private final java.util.Map<String, String> drafts = new java.util.HashMap<>();
	private EditBox search;
	private EditBox input;
	private Button pin;
	private Button clear;
	private int toolbarHeight;
	private Button previous;
	private Button next;
	private List<String> visiblePlayers = List.of();
	private int page;
	private int offset;
	private int revision;
	private int left;
	private int right;
	private int top;
	private int bottom;
	private int split;
	private String selected = "";
	private String error = "";

	DialogScreen(Screen parent) {
		super(Component.literal("Мессенджер"));
		this.parent = parent;
	}

	private Button button(String text, int x, int y, int w, Runnable action) {
		return addRenderableWidget(StyledButton.create(Component.literal(text), ignored -> action.run())
				.bounds(x, y, w, 20).build());
	}

	@Override
	protected void init() {
		left = Math.max(10, (width - 690) / 2);
		right = width - left;
		top = Math.max(10, (height - 360) / 2);
		bottom = height - top;
		split = left + Math.clamp((right - left) / 3, 104, 170);
		int column = split - left - 6;
		rows.clear();
		String filter = search == null ? "" : search.getValue();
		search = addRenderableWidget(new StyledEditBox(font, left, top, column - 23, 20, Component.literal("Поиск")));
		search.setHint(Component.literal("Ник игрока"));
		search.setValue(filter);
		search.setResponder(value -> {
			page = 0;
			refreshPlayers();
		});
		button("+", split - 26, top, 20, () -> choose(search.getValue().strip()));
		for (int i = 0; i < (bottom - top - 48) / 22; i++) {
			int row = i;
			rows.add(button("", left, top + 24 + row * 22, column, () -> choose(visiblePlayers.get(page * rows.size() + row))));
		}
		previous = button("<", left, bottom - 20, 24, () -> { page--; refreshPlayers(); });
		next = button(">", split - 30, bottom - 20, 24, () -> { page++; refreshPlayers(); });
		pin = button("Закрепить", split, top + 17, 72, this::togglePin);
		button("Профиль", split + 75, top + 17, 60, () -> {
			if (!selected.isEmpty()) ClientUi.setScreen(minecraft, new PlayerInfoScreen(this, selected));
		});
		boolean compact = right - split < 254;
		toolbarHeight = compact ? 22 : 0;
		clear = button("Очистить", compact ? split : split + 138, top + 17 + toolbarHeight, 64, this::confirmClear);
		button("Назад", right - 48, top + 17 + toolbarHeight, 48, this::onClose);
		input = addRenderableWidget(new StyledEditBox(font, split, bottom - 20, right - split - 69, 20,
				Component.literal("Сообщение")));
		input.setMaxLength(MessageValidator.MAX_PRIVATE_MESSAGE_LENGTH);
		input.setHint(Component.literal("Сообщение"));
		input.setResponder(value -> drafts.put(selected, value));
		button("Отправить", right - 66, bottom - 20, 66, this::send);
		input.setValue(drafts.getOrDefault(selected, ""));
		refresh();
	}

	private List<String> players() {
		return dialogs.players(session.normalizedAddress(), CndlChatPlusClient.CONFIG.pinnedDialogs, search.getValue());
	}

	private boolean pinned(String name) {
		return CndlChatPlusClient.CONFIG.pinnedDialogs.contains(PrivateDialogs.key(session.normalizedAddress(), name));
	}

	private boolean current() {
		return session.active() && session == CndlChatPlusClient.CONNECTION_GATE.state()
				&& CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot().isPresent();
	}

	private void confirmClear() {
		if (!current() || selected.isEmpty()) return;
		String player = selected;
		ClientUi.setScreen(minecraft, new net.minecraft.client.gui.screens.ConfirmScreen(confirmed -> {
			if (!current()) {
				ClientUi.setScreen(minecraft, null);
				return;
			}
			if (confirmed) {
				error = dialogs.clearConversation(player) ? "" : "Не удалось очистить беседу";
				offset = 0;
			}
			ClientUi.setScreen(minecraft, this);
		}, Component.literal("Очистить беседу с " + player + "?"),
				Component.literal("Все сообщения этой беседы исчезнут из мессенджера. Отменить удаление нельзя."),
				Component.literal("Очистить"), Component.literal("Отмена")));
	}

	private void togglePin() {
		if (!current() || selected.isEmpty()) return;
		var config = CndlChatPlusClient.CONFIG;
		String key = PrivateDialogs.key(session.normalizedAddress(), selected);
		boolean removed = config.pinnedDialogs.remove(key);
		if (!removed) config.pinnedDialogs.add(key);
		error = "";
		if (!ConfigManager.saveGlobalSettings(config)) {
			if (removed) config.pinnedDialogs.add(key);
			else config.pinnedDialogs.remove(key);
			error = "Не удалось сохранить";
		}
		page = 0;
		refresh();
	}

	private void choose(String player) {
		if (!PlayerNameValidator.validate(player).valid() || player.equalsIgnoreCase(minecraft.getUser().getName())) {
			error = "Введите ник другого игрока";
			return;
		}
		selected = player;
		offset = 0;
		error = "";
		input.setValue(drafts.getOrDefault(player, ""));
		setFocused(input);
		refresh();
	}

	private void send() {
		if (selected.isEmpty() || !current()) {
			error = "Сначала выберите собеседника";
			return;
		}
		var result = CndlChatPlusClient.SERVER_COMMANDS.privateMessage(selected, input.getValue());
		error = result.errorMessage();
		if (result.success()) {
			input.setValue("");
			offset = 0;
		}
		setFocused(input);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			if (input.isFocused()) { send(); return true; }
			if (search.isFocused()) { choose(search.getValue().strip()); return true; }
		}
		return super.keyPressed(event);
	}

	private void refreshPlayers() {
		var names = players();
		visiblePlayers = names;
		int size = rows.size();
		if (size == 0) return;
		page = Pagination.clampPage(page, names.size(), size);
		previous.active = page > 0;
		next.active = (page + 1) * size < names.size();
		for (int i = 0; i < size; i++) {
			Button row = rows.get(i);
			int index = page * size + i;
			row.visible = index < names.size();
			if (!row.visible) continue;
			String name = names.get(index);
			int count = dialogs.unread(name);
			String prefix = pinned(name) ? "★ " : "";
			String suffix = count > 0 ? " (" + count + ")" : "";
			row.setMessage(Component.literal(font.plainSubstrByWidth(prefix + name, row.getWidth() - 8 - font.width(suffix)) + suffix));
			row.active = !name.equalsIgnoreCase(selected);
		}
	}

	private void refresh() {
		revision = dialogs.revision();
		input.setEditable(!selected.isEmpty());
		pin.active = !selected.isEmpty();
		pin.setMessage(Component.literal(pinned(selected) ? "Открепить" : "Закрепить"));
		lines.clear();
		history = dialogs.history(selected);
		clear.active = !history.isEmpty();
		wrapped = 0;
		wrapVisibleLines();
		offset = Math.min(offset, Math.max(0, lines.size() - capacity()));
		if (offset == 0) dialogs.read(selected);
		refreshPlayers();
	}

	private void wrapVisibleLines() {
		while (wrapped < history.size() && lines.size() < offset + capacity()) {
			var line = history.get(history.size() - 1 - wrapped++);
			String label = TIME.format(Instant.ofEpochMilli(line.time())) + " " + (line.outgoing() ? "Вы" : line.player()) + " » ";
			lines.addAll(font.split(Component.literal(label).withStyle(line.outgoing()
					? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GREEN)
					.append(Component.literal(line.text()).withStyle(net.minecraft.ChatFormatting.WHITE)), right - split - 4).reversed());
		}
	}

	@Override
	public void tick() {
		if (!current()) ClientUi.setScreen(minecraft, null);
		else if (revision != dialogs.revision()) refresh();
	}

	private int capacity() {
		return Math.max(1, (bottom - top - 75 - toolbarHeight) / 11);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (x < split) {
			page += vertical > 0 ? -1 : 1;
			refreshPlayers();
		} else {
			offset = Math.max(0, offset + (int) Math.signum(vertical) * 3);
			wrapVisibleLines();
			offset = Math.min(offset, Math.max(0, lines.size() - capacity()));
			if (offset == 0) { dialogs.read(selected); refreshPlayers(); }
		}
		return true;
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(g, width, height);
		ScreenChrome.drawPanel(g, left - 6, top - 6, right - left + 12, bottom - top + 12);
		g.centeredText(font, Integer.toString(page + 1), (left + split) / 2, bottom - 14, textMuted());
		boolean online = !selected.isEmpty() && minecraft.getConnection() != null
				&& minecraft.getConnection().getPlayerInfoIgnoreCase(selected) != null;
		String heading = selected.isEmpty() ? "Выберите игрока или введите ник и +" : selected + (online ? " • онлайн" : " • офлайн");
		g.text(font, font.plainSubstrByWidth(heading, right - split), split, top + 3, online ? success() : text());
		int y = bottom - 45;
		for (int i = offset; i < Math.min(lines.size(), offset + capacity()); i++, y -= 11) {
			g.text(font, lines.get(i), split, y, text());
		}
		String notice = error.isEmpty() && offset > 0 ? "Ниже строк: " + offset : error;
		if (dialogs.failed() && error.isEmpty()) notice = "Не удалось сохранить переписку";
		g.text(font, font.plainSubstrByWidth(notice, right - split), split, bottom - 32, error.isEmpty() && !dialogs.failed() ? textMuted() : danger());
	}

	@Override public void onClose() { ClientUi.setScreen(minecraft, parent); }
	@Override public boolean isPauseScreen() { return false; }
}
