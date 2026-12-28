package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ChatBookmarksScreen extends CompatScreen {
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm");
	private final Screen parent;
	private final ChatBookmarkStore store;
	private String selectedId;
	private boolean trash;
	private int entryCount;
	private int checkTicks;
	private boolean creating;
	private String draft = "";
	private int page;
	private int panelX;
	private int panelY;
	private int panelWidth;
	private int panelHeight;
	private String status = "";
	private boolean statusError;
	private EditBox textBox;

	public ChatBookmarksScreen(Screen parent, ChatBookmarkStore store) {
		super(Component.literal("Заметки"));
		this.parent = parent;
		this.store = store;
	}

	@Override
	protected void init() {
		panelWidth = Math.min(720, width - 24);
		panelHeight = Math.min(340, height - 24);
		panelX = (width - panelWidth) / 2;
		panelY = (height - panelHeight) / 2;
		List<ChatBookmark> bookmarks = entries();
		entryCount = bookmarks.size();
		addRenderableWidget(StyledButton.create(Component.literal(trash ? "К заметкам" : "Корзина"), ignored -> {
			store.purgeExpired();
			trash = !trash;
			selectedId = null;
			creating = false;
			page = 0;
			statusError = false;
			status = trash ? "Срок хранения — 7 дней" : "";
			rebuild();
		}).bounds(panelX + panelWidth - 104, panelY + 32, 88, FIELD_HEIGHT).build());
		boolean narrow = panelWidth < 520;
		int pageSize = Math.clamp((panelHeight - (narrow ? 162 : 140)) / 24, 1, 6);
		if (!trash) addRenderableWidget(StyledButton.create(Component.literal("+ Новая заметка"), ignored -> {
			selectedId = null;
			creating = true;
			status = "";
			rebuild();
			setFocused(textBox);
		}).bounds(panelX + 16, panelY + 32, 116, FIELD_HEIGHT).build());
		page = Pagination.clampPage(page, bookmarks.size(), pageSize);
		int start = page * pageSize;
		for (int row = 0; row < pageSize && start + row < bookmarks.size(); row++) {
			ChatBookmark bookmark = bookmarks.get(start + row);
			Button button = addRenderableWidget(StyledButton.create(Component.literal(rowLabel(bookmark)), ignored -> {
				selectedId = bookmark.id();
				creating = false;
				status = "";
				rebuild();
			}).bounds(panelX + 16, panelY + 58 + row * 24, panelWidth - 32, FIELD_HEIGHT).build());
			button.active = !bookmark.id().equals(selectedId);
		}

		ChatBookmark selected = selected();
		if (!trash && (creating || selected != null)) {
			int editorY = panelY + panelHeight - (narrow ? 104 : 82);
			textBox = new StyledEditBox(font, panelX + 16, editorY, panelWidth - 120, FIELD_HEIGHT,
					Component.literal("Текст заметки"));
			textBox.setMaxLength(ChatBookmarkStore.MAX_TEXT_LENGTH);
			textBox.setValue(creating ? draft : selected.text());
			if (creating) textBox.setResponder(value -> draft = value);
			textBox.setHint(Component.literal("Текст заметки"));
			addRenderableWidget(textBox);
			addRenderableWidget(StyledButton.create(Component.literal("Сохранить"), ignored -> save())
					.bounds(panelX + panelWidth - 96, editorY, 80, FIELD_HEIGHT).build());
		} else {
			textBox = null;
		}
		int controlsY = panelY + panelHeight - (narrow ? 52 : 30);
		Button previous = addRenderableWidget(StyledButton.create(Component.literal("<"), ignored -> {
			page--;
			rebuild();
		}).bounds(panelX + 16, controlsY, 28, FIELD_HEIGHT).build());
		previous.active = page > 0;
		Button next = addRenderableWidget(StyledButton.create(Component.literal(">"), ignored -> {
			page++;
			rebuild();
		}).bounds(panelX + 48, controlsY, 28, FIELD_HEIGHT).build());
		next.active = page < Pagination.maxPage(bookmarks.size(), pageSize);
		Button copy = addRenderableWidget(StyledButton.create(Component.literal("Копировать"), ignored -> copy())
				.bounds(panelX + 88, controlsY, narrow ? 86 : 98, FIELD_HEIGHT).build());
		Button delete = addRenderableWidget(StyledButton.create(Component.literal(trash ? "Вернуть" : "Удалить"), ignored -> delete())
				.bounds(panelX + (narrow ? 178 : 190), controlsY, narrow ? 70 : 82, FIELD_HEIGHT).build());
		Button clear = addRenderableWidget(StyledButton.create(Component.literal("Очистить все"), ignored ->
				ClientUi.setScreen(minecraft, new ChatBookmarksClearScreen(this, store, this::cleared)))
				.bounds(narrow ? panelX + 16 : panelX + 280, narrow ? controlsY + 24 : controlsY,
						narrow ? 104 : 104, FIELD_HEIGHT).build());
		copy.active = selected != null;
		delete.active = selected != null;
		clear.visible = !trash;
		clear.active = !bookmarks.isEmpty();
		addRenderableWidget(StyledButton.create(Component.literal("Готово"), ignored -> onClose())
				.bounds(panelX + panelWidth - 96, narrow ? controlsY + 24 : controlsY, 80, FIELD_HEIGHT).build());
	}

	private String rowLabel(ChatBookmark bookmark) {
		String date = DATE.format(Instant.ofEpochMilli(bookmark.savedAtMillis()).atZone(ZoneId.systemDefault()));
		String channel = channelName(bookmark.channel());
		String sender = bookmark.sender() == null ? "" : " " + bookmark.sender();
		String prefix = "[" + date + "] [" + channel + "]" + sender + " | ";
		String text = bookmark.text().replace('\n', ' ');
		String full = prefix + text;
		int availableWidth = panelWidth - 44;
		if (font.width(full) <= availableWidth) return full;
		return font.plainSubstrByWidth(full, availableWidth - font.width("...")) + "...";
	}

	private static String channelName(String value) {
		if (ChatBookmarkStore.NOTE.equals(value)) return "Заметка";
		try {
			return ChatTab.valueOf(value).displayName();
		} catch (IllegalArgumentException exception) {
			return "Система";
		}
	}

	private void copy() {
		ChatBookmark bookmark = selected();
		if (bookmark != null) minecraft.keyboardHandler.setClipboard(bookmark.text());
	}

	private void delete() {
		if (selected() == null) return;
		boolean changed = trash ? store.restore(selectedId) : store.remove(selectedId);
		status = !changed ? "Запись недоступна" : !store.lastSaveSucceeded() ? "Не удалось сохранить изменения"
				: trash ? "Заметка восстановлена" : "В корзине на 7 дней";
		statusError = !changed || !store.lastSaveSucceeded();
		selectedId = null;
		rebuild();
	}

	private void save() {
		String text = textBox.getValue();
		if (text.isBlank()) {
			status = "Введите текст заметки";
			statusError = true;
			return;
		}
		if (creating) {
			ChatBookmark note = store.addNote(text);
			if (note == null) {
				status = "Не удалось создать заметку";
				statusError = true;
				return;
			}
			creating = false;
			draft = "";
			selectedId = note.id();
			page = 0;
		} else if (!store.updateText(selectedId, text)) {
			status = "Не удалось изменить заметку";
			statusError = true;
			return;
		}
		status = store.lastSaveSucceeded() ? "Заметка сохранена" : "Не удалось сохранить изменения";
		statusError = !store.lastSaveSucceeded();
		rebuild();
	}

	private void cleared() {
		selectedId = null;
		page = 0;
		status = store.lastSaveSucceeded() ? "Заметки в корзине на 7 дней" : "Не удалось сохранить очистку";
		statusError = !store.lastSaveSucceeded();
	}

	private ChatBookmark selected() {
		if (selectedId == null) return null;
		return entries().stream().filter(bookmark -> selectedId.equals(bookmark.id())).findFirst().orElse(null);
	}

	private List<ChatBookmark> entries() {
		return trash ? store.trash() : store.snapshot();
	}

	@Override
	public void tick() {
		if (!trash || ++checkTicks < 20) return;
		checkTicks = 0;
		if (entryCount != entries().size()) {
			if (selected() == null) selectedId = null;
			rebuild();
		}
	}

	private void rebuild() {
		clearWidgets();
		init();
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(graphics, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(graphics, panelX, panelY, panelWidth, panelHeight);
		ScreenChrome.drawHeader(graphics, font, title, width / 2, panelY + 12);
		if (!creating && selectedId == null && entryCount == 0) {
			graphics.centeredText(font, trash ? "Корзина пуста" : "Заметок пока нет", width / 2, panelY + 74, textMuted());
		}
		if (!status.isEmpty()) graphics.centeredText(font, status, width / 2,
				panelY + panelHeight - (panelWidth < 520 ? 68 : 46),
				statusError ? danger() : success());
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
