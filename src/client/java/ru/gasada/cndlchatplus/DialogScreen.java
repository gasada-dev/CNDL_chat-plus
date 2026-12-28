package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class DialogScreen extends CompatScreen {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());
	private final Screen parent;
	private final VanillaBoxConnectionGate.State session = CndlChatPlusClient.CONNECTION_GATE.state();
	private final PrivateDialogs dialogs = CndlChatPlusClient.DIALOGS;
	private final List<Button> rows = new ArrayList<>();
	private record Bubble(List<FormattedCharSequence> lines, int width, int height, boolean outgoing,
			String time, LocalDate date, boolean firstOfDay, int index, boolean divider) {
		int extent() {
			return height + 5 + (divider ? 17 : 0) + (firstOfDay ? 17 : 0);
		}
	}

	private final List<Bubble> bubbles = new ArrayList<>();
	private int contentHeight;
	private int firstVisible;
	private int skippedHeight;
	private List<PrivateDialogs.Line> history = List.of();
	private int wrapped;
	private final java.util.Map<String, String> drafts = new java.util.HashMap<>();
	private EditBox search;
	private EditBox input;
	private enum Folder { INBOX, ARCHIVE, TRASH }
	private Folder folder = Folder.INBOX;
	private Button folderButton;
	private Button archive;
	private Button stars;
	private Button star;
	private Button forward;
	private Button copy;
	private Button delete;
	private Button cancel;
	private boolean favorites;
	private final java.util.SortedSet<Integer> selection = new java.util.TreeSet<>();
	private List<Integer> favoriteIndices = List.of();
	private int divider = -1;
	private boolean revealUnread;
	private int displayedCount;
	private Button pin;
	private Button clear;
	private Button profile;
	private Button menu;
	private Button send;
	private boolean expanded;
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

	DialogScreen(Screen parent, String player) {
		this(parent);
		selected = player;
		divider = dialogs.firstUnread(player);
		revealUnread = divider >= 0;
		if (dialogs.archived(player)) folder = Folder.ARCHIVE;
	}

	private Button button(String text, int x, int y, int w, Runnable action) {
		return addRenderableWidget(StyledButton.create(Component.literal(text), ignored -> action.run())
				.bounds(x, y, w, 20).build());
	}

	@Override
	protected void init() {
		left = Math.max(12, (width - 740) / 2);
		right = width - left;
		top = Math.max(12, (height - 410) / 2);
		bottom = height - top;
		split = left + Math.clamp((right - left) / 3, 110, 214);
		int column = split - left - 12;
		rows.clear();
		folderButton = button("", left, top - 4, column, this::cycleFolder);
		folderButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Беседы / Архив / Корзина")));
		String filter = search == null ? "" : search.getValue();
		search = addRenderableWidget(new StyledEditBox(font, left, top + 18, column - 24, 20, Component.literal("Поиск")));
		search.setHint(Component.literal(column < 130 ? "Ник" : "Найти игрока…"));
		search.setValue(filter);
		search.setResponder(value -> {
			page = 0;
			refreshPlayers();
		});
		button("+", left + column - 20, top + 18, 20, () -> choose(search.getValue().strip()))
				.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Начать беседу по нику")));
		for (int i = 0; i < (bottom - top - 92) / 34; i++) {
			int row = i;
			rows.add(addRenderableWidget(new StyledButton(left, top, column, 32, Component.empty(),
					ignored -> openRow(visiblePlayers.get(page * rows.size() + row))) {
				@Override void drawButton(CompatGraphics g) {
					drawConversation(g, this, page * rows.size() + row);
				}
			}));
		}
		previous = button("<", left, bottom - 20, 22, () -> { page--; refreshPlayers(); });
		next = button(">", left + column - 22, bottom - 20, 22, () -> { page++; refreshPlayers(); });
		menu = button("•••", right - 78, top, 26, () -> { expanded = !expanded; refresh(); });
		menu.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Действия с беседой")));
		button("Назад", right - 48, top, 48, this::onClose);
		int action = Math.min(80, (right - split - 6) / 3);
		pin = button("Закрепить", split, top + 26, action, this::togglePin);
		profile = button("Профиль", split + action + 3, top + 26, action, () -> {
			if (!selected.isEmpty()) ClientUi.setScreen(minecraft, new PlayerProfileScreen(this, selected));
		});
		clear = button("Очистить", split + 2 * action + 6, top + 26, action, this::confirmClear);
		archive = button("", split, top + 49, action, () -> {
			dialogs.toggleArchive(selected);
			resetView();
		});
		stars = button("", split + action + 3, top + 49, action * 2 + 3, () -> {
			favorites = !favorites;
			offset = 0;
			selection.clear();
			expanded = false;
			refresh();
		});
		int half = (right - split - 3) / 2;
		star = button("", split, bottom - 43, half, this::toggleFavorite);
		forward = button("Переслать", split + half + 3, bottom - 43, half, this::forward);
		copy = button("Копировать", split, bottom - 20, half, () -> {
			minecraft.keyboardHandler.setClipboard(selectedText());
			selection.clear();
			refresh();
		});
		delete = button("Удалить", split + half + 3, bottom - 20, half - 23, this::confirmDelete);
		cancel = button("×", right - 20, bottom - 20, 20, () -> { selection.clear(); refresh(); });
		input = addRenderableWidget(new StyledEditBox(font, split, bottom - 20, right - split - 69, 20,
				Component.literal("Сообщение")));
		input.setMaxLength(MessageValidator.MAX_PRIVATE_MESSAGE_LENGTH);
		input.setHint(Component.literal(right - split < 215 ? "Сообщение" : "Напишите сообщение…"));
		input.setResponder(value -> drafts.put(selected, value));
		send = button("Отправить", right - 66, bottom - 20, 66, this::send);
		input.setValue(drafts.getOrDefault(selected, ""));
		refresh();
	}

	private List<String> players() {
		if (folder == Folder.TRASH) return dialogs.deletedPlayers().stream()
				.filter(name -> name.toLowerCase(java.util.Locale.ROOT).contains(search.getValue().strip().toLowerCase(java.util.Locale.ROOT)))
				.toList();
		String query = search.getValue().strip();
		List<String> online = folder == Folder.INBOX && !query.isEmpty()
				? new PlayerSuggestionProvider().suggest(minecraft, query, Integer.MAX_VALUE) : List.of();
		return dialogs.players(session.normalizedAddress(), CndlChatPlusClient.CONFIG.pinnedDialogs, query,
				folder == Folder.ARCHIVE, online);
	}

	private void cycleFolder() {
		folder = switch (folder) {
			case INBOX -> Folder.ARCHIVE;
			case ARCHIVE -> Folder.TRASH;
			case TRASH -> Folder.INBOX;
		};
		dialogs.purgeExpired();
		resetView();
	}

	private void resetView() {
		selected = "";
		selection.clear();
		divider = -1;
		revealUnread = false;
		offset = page = 0;
		favorites = expanded = false;
		error = "";
		search.setValue("");
		refresh();
	}

	private void openRow(String player) {
		if (folder != Folder.TRASH) {
			choose(player);
			return;
		}
		ClientUi.setScreen(minecraft, new net.minecraft.client.gui.screens.ConfirmScreen(ok -> {
			if (!current()) { ClientUi.setScreen(minecraft, null); return; }
			if (ok && dialogs.restore(player)) {
				folder = Folder.INBOX;
				resetView();
				choose(player);
			} else if (ok) error = "Не удалось восстановить беседу";
			ClientUi.setScreen(minecraft, this);
		}, Component.literal("Восстановить беседу с " + player + "?"),
				Component.literal("Удалённые сообщения добавятся к текущей переписке.")));
	}

	private boolean pinned(String name) {
		if (folder == Folder.TRASH) return false;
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
				if (dialogs.clearConversation(player)) resetView();
				else error = "Не удалось очистить беседу";
				offset = 0;
			}
			ClientUi.setScreen(minecraft, this);
		}, Component.literal("Очистить беседу с " + player + "?"),
				Component.literal("Беседу можно восстановить из корзины в течение 7 дней."),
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
		expanded = false;
		selected = player;
		folder = dialogs.archived(player) ? Folder.ARCHIVE : Folder.INBOX;
		divider = dialogs.firstUnread(player);
		revealUnread = divider >= 0;
		selection.clear();
		favorites = false;
		offset = 0;
		error = "";
		input.setValue(drafts.getOrDefault(player, ""));
		refresh();
		setFocused(input);
	}

	private String selectedText() {
		return selection.stream().map(i -> history.get(i).text()).collect(java.util.stream.Collectors.joining("\n"));
	}

	private void toggleFavorite() {
		dialogs.favorite(selected, selection, !allStarred());
		selection.clear();
		refresh();
	}

	private boolean allStarred() {
		return selection.stream().allMatch(i -> history.get(i).favorite());
	}

	private void forward() {
		String ownName = minecraft.getUser().getName();
		String text = selection.stream().map(i -> history.get(i).quote(ownName))
				.collect(java.util.stream.Collectors.joining(" "));
		var validation = MessageValidator.validate(text, MessageValidator.MessageType.PRIVATE_MESSAGE);
		if (!validation.valid()) { error = validation.errorMessage(); return; }
		ClientUi.setScreen(minecraft, new ForwardScreen(this, text, session));
	}

	void forwarded() {
		selection.clear();
		error = "";
	}

	private void confirmDelete() {
		var indices = java.util.Set.copyOf(selection);
		ClientUi.setScreen(minecraft, new net.minecraft.client.gui.screens.ConfirmScreen(ok -> {
			if (!current()) { ClientUi.setScreen(minecraft, null); return; }
			if (ok && dialogs.delete(selected, indices)) {
				selection.clear();
				divider = dialogs.firstUnread(selected);
				error = "";
			} else if (ok) error = "Не удалось удалить сообщения";
			ClientUi.setScreen(minecraft, this);
		}, Component.literal("Удалить выбранные сообщения (" + indices.size() + ")?"),
				Component.literal("Вернуть их можно через корзину в течение 7 дней.")));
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
			scrollTo(0);
			refreshPlayers();
		}
		setFocused(input);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			if (input.visible && input.isFocused()) { send(); return true; }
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
		int y = top + 42;
		for (int i = 0; i < size; i++) {
			Button row = rows.get(i);
			int index = page * size + i;
			row.visible = index < names.size();
			if (!row.visible) continue;
			String name = names.get(index);
			if (i == 0 || pinned(name) != pinned(names.get(index - 1))) y += 14;
			row.setY(y);
			y += 34;
			row.setMessage(Component.literal(name));
			row.active = !name.equalsIgnoreCase(selected);
		}
	}

	private void refresh() {
		int appended = offset > 0 && !favorites && revision != dialogs.revision()
				? Math.max(0, dialogs.history(selected).size() - displayedCount) : 0;
		revision = dialogs.revision();
		folderButton.setMessage(Component.literal(switch (folder) {
			case INBOX -> "Беседы ▾";
			case ARCHIVE -> "Архив ▾";
			case TRASH -> "Корзина ▾";
		}));
		boolean selecting = !selection.isEmpty();
		menu.active = menu.visible = !selected.isEmpty() && !selecting;
		input.visible = send.visible = menu.active && !favorites;
		star.visible = copy.visible = delete.visible = forward.visible = cancel.visible = selecting;
		star.setMessage(Component.literal(allStarred() ? "Снять ★" : "В избранное"));
		archive.visible = stars.visible = expanded && menu.active;
		archive.setMessage(Component.literal(dialogs.archived(selected) ? "Вернуть" : "В архив"));
		stars.setMessage(Component.literal(favorites ? "Все сообщения" : "★ Избранные"));
		pin.visible = profile.visible = clear.visible = expanded && menu.active;
		pin.setMessage(Component.literal(pinned(selected) ? "Открепить" : "Закрепить"));
		bubbles.clear();
		contentHeight = 0;
		firstVisible = 0;
		skippedHeight = 0;
		history = dialogs.history(selected);
		displayedCount = history.size();
		clear.active = archive.active = !history.isEmpty();
		favoriteIndices = favorites ? java.util.stream.IntStream.range(0, history.size())
				.filter(i -> history.get(i).favorite()).boxed().toList() : List.of();
		wrapped = 0;
		if (revealUnread && divider >= 0 && !favorites) {
			wrapLatest(history.size() - divider, 0);
			offset = Math.max(0, contentHeight - (messagesBottom() - messagesTop()));
			revealUnread = false;
		} else if (appended > 0) {
			wrapLatest(appended, 0);
			offset += contentHeight;
		}
		scrollTo(offset);
		refreshPlayers();
	}

	private int messagesTop() {
		return top + (expanded ? 74 : 26);
	}

	private int messagesBottom() {
		return bottom - (selection.isEmpty() ? 36 : 59);
	}

	private int messageCount() {
		return favorites ? favoriteIndices.size() : history.size();
	}

	private int sourceIndex(int index) {
		return favorites ? favoriteIndices.get(index) : index;
	}

	private static LocalDate day(PrivateDialogs.Line line) {
		return Instant.ofEpochMilli(line.time()).atZone(TIME.getZone()).toLocalDate();
	}

	private void wrapLatest(int count, int pixels) {
		while (wrapped < messageCount() && (wrapped < count || contentHeight < pixels)) {
			int positionInList = messageCount() - 1 - wrapped++;
			int index = sourceIndex(positionInList);
			var line = history.get(index);
			var parts = font.split(Component.literal(line.text()), (right - split) * 4 / 5 - 14);
			String time = TIME.format(Instant.ofEpochMilli(line.time()));
			int w = Math.max(font.width("★ " + time), parts.stream().mapToInt(font::width).max().orElse(0)) + 14;
			int h = parts.size() * 11 + 19;
			LocalDate date = day(line);
			boolean first = positionInList == 0 || !date.equals(day(history.get(sourceIndex(positionInList - 1))));
			bubbles.add(new Bubble(parts, w, h, line.outgoing(), time, date, first, index, !favorites && divider == index));
			contentHeight += bubbles.getLast().extent();
		}
	}

	private void scrollTo(int position) {
		int viewport = Math.max(1, messagesBottom() - messagesTop());
		wrapLatest(0, position + viewport);
		offset = Math.clamp(position, 0, Math.max(0, contentHeight - viewport));
		while (firstVisible < bubbles.size() && skippedHeight + bubbles.get(firstVisible).extent() <= offset) {
			skippedHeight += bubbles.get(firstVisible++).extent();
		}
		while (firstVisible > 0 && skippedHeight > offset) {
			skippedHeight -= bubbles.get(--firstVisible).extent();
		}
		if (offset == 0 && !favorites && current()) dialogs.read(selected);
	}

	@Override
	public void tick() {
		if (!current()) ClientUi.setScreen(minecraft, null);
		else if (revision != dialogs.revision()) {
			if ((offset > 0 || favorites) && dialogs.unread(selected) > 0) divider = dialogs.firstUnread(selected);
			refresh();
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && event.y() >= messagesTop() && event.y() < messagesBottom()) {
			int y = messagesBottom() + offset - skippedHeight;
			for (int i = firstVisible; i < bubbles.size() && y > messagesTop(); i++) {
				Bubble bubble = bubbles.get(i);
				int x = bubble.outgoing() ? right - bubble.width() : split;
				if (event.x() >= x && event.x() < x + bubble.width()
						&& event.y() >= y - bubble.height() && event.y() < y) {
					if (!selection.add(bubble.index())) selection.remove(bubble.index());
					expanded = false;
					error = "";
					setFocused(null);
					refresh();
					return true;
				}
				y -= bubble.extent();
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (x < split) {
			page += vertical > 0 ? -1 : 1;
			refreshPlayers();
		} else {
			scrollTo(offset + (int) Math.signum(vertical) * 33);
			if (offset == 0) refreshPlayers();
		}
		return true;
	}

	private void drawConversation(CompatGraphics g, Button row, int index) {
		String name = visiblePlayers.get(index);
		int x = row.getX(), y = row.getY(), end = x + row.getWidth();
		if (index == page * rows.size() || pinned(name) != pinned(visiblePlayers.get(index - 1))) {
			String heading = folder == Folder.TRASH ? "7 дней" : pinned(name) ? "Закреплённые"
					: folder == Folder.INBOX && !search.getValue().isBlank() ? "Результаты" : "Недавние";
			g.text(font, heading, x + 2, y - 11, textMuted());
		}
		if (!row.active || row.isHovered() || row.isFocused()) {
			g.roundedFill(x, y, end, y + 32, safeRadiusMedium(), row.active ? surfaceSecondary() : surfaceHover());
			if (!row.active) g.fill(x, y + 6, x + 2, y + 26, accent());
		}
		var info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfoIgnoreCase(name);
		if (info == null) {
			g.roundedFill(x + 5, y + 7, x + 23, y + 25, safeRadiusSmall(), surfaceHover());
			g.centeredText(font, name.substring(0, 1), x + 14, y + 12, accentSoft());
		} else {
			g.face(info, x + 5, y + 7, 18);
			g.roundedFill(x + 19, y + 21, x + 25, y + 27, 3, online());
		}
		if (folder == Folder.TRASH) {
			g.text(font, font.plainSubstrByWidth(name, end - x - 32), x + 29, y + 5, text());
			g.text(font, "Вернуть", x + 29, y + 18, accentSoft());
			return;
		}
		var messages = dialogs.history(name);
		var last = messages.isEmpty() ? null : messages.getLast();
		String preview = last == null ? "Начать беседу" : (last.outgoing() ? "Вы: " : "") + last.text();
		String time = last == null || row.getWidth() < 130 ? "" : TIME.format(Instant.ofEpochMilli(last.time()));
		int count = dialogs.unread(name);
		String badge = count == 0 ? "" : count > 99 ? "99+" : Integer.toString(count);
		int available = end - x - 36;
		g.text(font, font.plainSubstrByWidth(name, available - font.width(time)), x + 29, y + 5, text());
		g.text(font, time, end - 4 - font.width(time), y + 5, textMuted());
		g.text(font, font.plainSubstrByWidth(preview, available - font.width(badge)), x + 29, y + 18, textMuted());
		g.text(font, badge, end - 4 - font.width(badge), y + 18, chatBadge());
	}

	private void drawHistory(CompatGraphics g) {
		int y = messagesBottom() + offset - skippedHeight;
		int start = messagesTop();
		LocalDate today = LocalDate.now(TIME.getZone());
		g.clip(split, start, right, messagesBottom());
		for (int i = firstVisible; i < bubbles.size() && y > start; i++) {
			Bubble b = bubbles.get(i);
			y -= b.height();
			if (y < messagesBottom()) {
				int x = b.outgoing() ? right - b.width() : split;
				g.roundedFill(x, y, x + b.width(), y + b.height(), safeRadiusMedium(),
						b.outgoing() ? surfaceHover() : surfaceSecondary());
				if (selection.contains(b.index())) g.outline(x, y, b.width(), b.height(), accent());
				if (history.get(b.index()).favorite()) g.text(font, "★", x + 6, y + b.height() - 13, accentSoft());
				int lineY = y + 5;
				for (var part : b.lines()) {
					g.text(font, part, x + 7, lineY, text());
					lineY += 11;
				}
				g.text(font, b.time(), x + b.width() - 7 - font.width(b.time()), lineY + 1,
						b.outgoing() ? accentSoft() : textMuted());
			}
			y -= 5;
			if (b.divider()) {
				y -= 17;
				g.centeredText(font, "Новые сообщения", (split + right) / 2, y + 4, accentSoft());
			}
			if (b.firstOfDay()) {
				y -= 17;
				String label = b.date().equals(today) ? "Сегодня" : b.date().equals(today.minusDays(1))
						? "Вчера" : DATE.format(b.date());
				g.centeredText(font, label, (split + right) / 2, y + 4, textMuted());
			}
		}
		g.endClip();
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(g, width, height);
		ScreenChrome.drawPanel(g, left - 8, top - 8, right - left + 16, bottom - top + 16);
		g.roundedFill(left - 5, top - 5, split - 7, bottom + 5, safeRadiusMedium(), surfacePressed());
		g.centeredText(font, Integer.toString(page + 1), (left + split - 12) / 2, bottom - 14, textMuted());
		if (visiblePlayers.isEmpty()) {
			g.text(font, search.getValue().isBlank() ? "Пока нет бесед" : "Нет совпадений", left + 2, top + 51, textMuted());
		}
		int center = (split + right) / 2;
		if (selected.isEmpty()) {
			int y = (top + bottom) / 2 - 18;
			g.centeredText(font, folder == Folder.TRASH ? "Восстановление" : "Выберите беседу", center, y, text());
			g.centeredText(font, folder == Folder.TRASH ? "Выберите игрока слева" : "Или введите ник слева", center, y + 17, textMuted());
			g.centeredText(font, folder == Folder.TRASH ? "Срок хранения — 7 дней" : "и нажмите «+»", center, y + 29, textMuted());
		} else {
			boolean connected = minecraft.getConnection() != null
					&& minecraft.getConnection().getPlayerInfoIgnoreCase(selected) != null;
			g.text(font, font.plainSubstrByWidth(selected, right - split - 82), split, top + 1, text());
			g.text(font, favorites ? "★ Избранные" : connected ? "В сети" : "Не в сети", split, top + 12, connected ? online() : textMuted());
			if (messageCount() == 0) g.centeredText(font, favorites ? "Нет избранных" : "Напишите первым", center, (top + bottom) / 2, textMuted());
			else drawHistory(g);
		}
		String notice = error.isEmpty() && offset > 0 ? "↓ Сообщения ниже" : error;
		if (error.isEmpty() && !selection.isEmpty()) notice = "Выбрано: " + selection.size();
		else if (notice.isEmpty() && messageCount() > 0) notice = "лкм по сообщению для пересылки";
		if (dialogs.failed() && error.isEmpty()) notice = "Не удалось сохранить переписку";
		g.text(font, font.plainSubstrByWidth(notice, right - split), split, messagesBottom() + 4,
				error.isEmpty() && !dialogs.failed() ? textMuted() : danger());
	}

	@Override public void onClose() { ClientUi.setScreen(minecraft, parent); }
	@Override public boolean isPauseScreen() { return false; }
}
