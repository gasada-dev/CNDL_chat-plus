package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

final class PlayerProfileScreen extends CompatScreen {
	private record Line(int x, int y, FormattedCharSequence text, int color) { }

	private final Screen parent;
	private final PlayerSuggestionProvider suggestions = new PlayerSuggestionProvider();
	private final List<Button> suggestionButtons = new ArrayList<>();
	private final List<Line> lines = new ArrayList<>();
	private EditBox playerBox;
	private Button update;
	private Button chat;
	private Button mail;
	private String playerValue = "";
	private String selectedPlayer;
	private PlayerInfoProfile profile;
	private PlayerLookupData lookupData;
	private String status = "";
	private int statusColor = textMuted();
	private boolean loading;
	private int requestSerial;
	private long observedGeneration;
	private Object observedConnection;
	private boolean contextObserved;
	private int left;
	private int top;
	private int bottom;
	private int right;
	private int contentX;
	private int scroll;
	private int maxScroll;

	PlayerProfileScreen(Screen parent) {
		super(Component.literal("Информация об игроке"));
		this.parent = parent;
	}

	PlayerProfileScreen(Screen parent, String player) {
		this(parent);
		playerValue = player;
		if (PlayerNameValidator.validate(player).valid()) select(player);
	}

	@Override
	protected void init() {
		left = Math.max(10, (width - 570) / 2);
		top = Math.max(10, (height - 310) / 2);
		right = width - left;
		bottom = height - top;
		int sidebar = Math.clamp((right - left) / 3, 118, 166);
		contentX = left + sidebar + 14;
		int x = left + 11;
		int w = sidebar - 22;
		playerBox = addRenderableWidget(new StyledEditBox(font, x, top + 31, w, FIELD_HEIGHT, Component.literal("Ник игрока")));
		playerBox.setMaxLength(PlayerNameValidator.MAX_LENGTH);
		playerBox.setHint(Component.literal("Введите ник"));
		playerBox.setValue(playerValue);
		playerBox.setResponder(value -> {
			playerValue = value;
			if (!value.strip().equalsIgnoreCase(selectedPlayer)) {
				requestSerial++;
				loading = false;
				selectedPlayer = null;
				profile = null;
				lookupData = null;
				status = "";
				layoutDetails();
			}
			refreshSuggestions();
		});
		update = addRenderableWidget(StyledButton.create(Component.literal("Обновить"), ignored -> refresh())
				.bounds(x, top + 56, w, FIELD_HEIGHT)
				.tooltip(Tooltip.create(Component.literal("Загрузить профиль · Enter"))).build());
		int actionWidth = Math.min(94, (right - contentX - 18) / 2);
		chat = addRenderableWidget(StyledButton.create(Component.literal("Переписка"), ignored -> {
			if (selectedPlayer != null) ClientUi.setScreen(minecraft, new DialogScreen(this, selectedPlayer));
		}).bounds(contentX, bottom - 30, actionWidth, FIELD_HEIGHT).build());
		mail = addRenderableWidget(StyledButton.create(Component.literal("Почта"), ignored -> {
			if (selectedPlayer != null) ClientUi.setScreen(minecraft, new MailScreen(this, selectedPlayer));
		}).bounds(contentX + actionWidth + 4, bottom - 30, actionWidth, FIELD_HEIGHT).build());
		suggestionButtons.clear();
		int step = Math.min(30, (bottom - top - 131) / 4);
		for (int i = 0; i < 4; i++) {
			var button = new StyledButton(x - 4, top + 95 + i * step, w + 8, step - 1, Component.empty(),
					clicked -> select(clicked.getMessage().getString())) {
				@Override
				void drawButton(CompatGraphics g) {
					String name = getMessage().getString();
					boolean selected = name.equalsIgnoreCase(selectedPlayer);
					int y = getY() + getHeight() / 2;
					if (isHovered() || isFocused() || selected) {
						g.roundedFill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), safeRadiusSmall(), surfaceHover());
					}
					var connection = minecraft.getConnection();
					var info = connection == null ? null : connection.getPlayerInfoIgnoreCase(name);
					if (info != null) g.face(info, getX() + 4, y - 7, 14);
					g.text(font, font.plainSubstrByWidth(name, getWidth() - 26), getX() + 23, y - 4,
							selected ? accentSoft() : text());
				}
			};
			suggestionButtons.add(addRenderableWidget(button));
		}
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(x, bottom - 30, w, FIELD_HEIGHT).build());
		refreshSuggestions();
		layoutDetails();
		setInitialFocus(playerBox);
	}

	private void select(String player) {
		if (playerBox != null) playerBox.setValue(player);
		if (player.equalsIgnoreCase(selectedPlayer)) return;
		requestSerial++;
		loading = false;
		selectedPlayer = player;
		profile = CndlChatPlusClient.PLAYER_INFO == null ? null
				: CndlChatPlusClient.PLAYER_INFO.cached(player).orElse(null);
		lookupData = null;
		status = profile == null ? "" : "Сохранённые данные сеанса";
		statusColor = textMuted();
		if (playerBox != null) {
			layoutDetails();
			refreshSuggestions();
			setFocused(playerBox);
		}
	}

	private void refresh() {
		if (loading) return;
		String player = playerBox.getValue().trim();
		PlayerNameValidator.ValidationResult validation = PlayerNameValidator.validate(player);
		if (!validation.valid()) {
			status = validation.errorMessage();
			statusColor = danger();
			return;
		}
		if (CndlChatPlusClient.PLAYER_INFO == null) {
			status = "Профили пока недоступны";
			statusColor = danger();
			return;
		}
		if (selectedPlayer == null || !selectedPlayer.equalsIgnoreCase(player)) {
			selectedPlayer = player;
			profile = null;
			lookupData = null;
		}
		loading = true;
		status = "Загрузка…";
		statusColor = textMuted();
		int serial = ++requestSerial;
		layoutDetails();
		refreshSuggestions();
		CndlChatPlusClient.PLAYER_INFO.refresh(player).whenComplete((result, error) ->
				minecraft.execute(() -> {
					if (serial != requestSerial) return;
					loading = false;
					if (error != null || result == null) {
						status = "Не удалось загрузить профиль";
						statusColor = danger();
					} else if (result.success()) {
						profile = result.profile();
						lookupData = result.lookupData();
						status = result.message().isBlank() ? "Профиль обновлён" : result.message();
						statusColor = result.fallback() ? textMuted() : success();
					} else {
						status = result.message();
						statusColor = danger();
					}

					layoutDetails();
					refreshSuggestions();
				}));
	}

	private void refreshSuggestions() {
		if (playerBox == null) return;
		chat.visible = mail.visible = selectedPlayer != null;
		chat.active = mail.active = selectedPlayer != null && !selectedPlayer.equalsIgnoreCase(minecraft.getUser().getName())
				&& CndlChatPlusClient.CONNECTION_GATE.active() && CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot().isPresent();
		update.active = !loading && !playerValue.isBlank();
		List<String> names = suggestions.suggest(minecraft, playerBox.getValue(), suggestionButtons.size());
		for (int index = 0; index < suggestionButtons.size(); index++) {
			Button button = suggestionButtons.get(index);
			button.visible = index < names.size();
			button.active = button.visible;
			if (button.visible && !button.getMessage().getString().equals(names.get(index))) {
				button.setMessage(Component.literal(names.get(index)));
				button.setTooltip(Tooltip.create(button.getMessage()));
			}
		}
	}

	private boolean isOnline() {
		return selectedPlayer != null && minecraft != null && minecraft.getConnection() != null
				&& minecraft.getConnection().getPlayerInfoIgnoreCase(selectedPlayer) != null;
	}

	@Override
	public void tick() {
		long generation = CndlChatPlusClient.VANILLA_BOX_RUNTIME == null ? -1L
				: CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot()
						.map(VanillaBoxSnapshot::generation).orElse(-1L);
		Object connection = minecraft == null ? null : minecraft.getConnection();
		if (!contextObserved) {
			contextObserved = true;
			observedGeneration = generation;
			observedConnection = connection;
		} else if (observedGeneration != generation || observedConnection != connection) {
			observedGeneration = generation;
			observedConnection = connection;
			requestSerial++;
			profile = null;
			lookupData = null;
			selectedPlayer = null;

			status = "Выберите игрока заново после смены подключения или настроек.";
			statusColor = textMuted();
			loading = false;
			layoutDetails();
			refreshSuggestions();
			return;
		}
		refreshSuggestions();
	}

	@Override
	public void onClose() {
		requestSerial++;
		ClientUi.setScreen(minecraft, parent);
	}

	private int viewportHeight() {
		return bottom - top - 114;
	}

	private void layoutDetails() {
		lines.clear();
		scroll = 0;
		int w = right - contentX - 18;
		int y = 0;
		String section = "";
		for (var row : PlayerProfileRow.collect(profile, lookupData)) {
			if (!row.section().equals(section)) {
				section = row.section();
				if (y > 0) y += 9;
				y = wrap(section, contentX, y, w, accentSoft()) + 6;
			}
			if (w < 215) {
				y = wrap(row.label(), contentX, y, w, textMuted()) + 1;
				y = wrap(row.value(), contentX, y, w, text()) + 7;
			} else {
				int labelWidth = Math.min(115, w * 2 / 5);
				int labelEnd = wrap(row.label(), contentX, y, labelWidth - 8, textMuted());
				int valueEnd = wrap(row.value(), contentX + labelWidth, y, w - labelWidth, text());
				y = Math.max(labelEnd, valueEnd) + 6;
			}
		}
		maxScroll = Math.max(0, y - viewportHeight());
	}

	private int wrap(String value, int x, int y, int width, int color) {
		for (var part : font.split(Component.literal(value), width)) {
			lines.add(new Line(x, y, part, color));
			y += 11;
		}
		return y;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (playerBox.isFocused() && (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER)) {
			refresh();
			return true;
		}
		if (event.key() == InputConstants.KEY_PAGEUP || event.key() == InputConstants.KEY_PAGEDOWN) {
			int direction = event.key() == InputConstants.KEY_PAGEUP ? -1 : 1;
			scroll = Math.clamp(scroll + direction * (viewportHeight() - 11), 0, maxScroll);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (maxScroll == 0 || vertical == 0) return super.mouseScrolled(x, y, horizontal, vertical);
		scroll = Math.clamp(scroll - (int) Math.signum(vertical) * 33, 0, maxScroll);
		return true;
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(graphics, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(g, left, top, right - left, bottom - top);
		g.roundedFill(left + 3, top + 3, contentX - 14, bottom - 3, safeRadiusLarge(), surfacePressed());
		g.text(font, "Поиск игрока", left + 11, top + 13, text());
		if (suggestionButtons.getFirst().visible) {
			g.text(font, "В сети", left + 11, top + 82, textMuted());
		}
		int w = right - contentX - 14;
		if (selectedPlayer != null) {
			boolean online = isOnline();
			FriendRowButton.drawIdentity(g, font, selectedPlayer, online ? "В сети" : "Нет в списке онлайн",
					online, contentX, top + 27, w, w < 215 ? 22 : 30);
		}
		if (selectedPlayer == null) {
			int y = (top + bottom) / 2 - 28;
			g.text(font, "Профиль игрока", contentX, y, accentSoft());
			g.textWithWordWrap(font, Component.literal("Введите ник или выберите игрока слева. Затем нажмите Enter или «Обновить»."),
					contentX, y + 18, w, textMuted());
		} else if (lines.isEmpty()) {
			if (!loading && status.isEmpty()) {
				g.textWithWordWrap(font, Component.literal("Нажмите «Обновить», чтобы загрузить профиль."),
						contentX, top + 58, w, textMuted());
			} else if (profile != null && !loading) {
				g.text(font, "Нет данных для показа", contentX, top + 58, textMuted());
			}
		} else {
			int start = top + 54;
			int end = start + viewportHeight();
			g.clip(contentX, start, right - 12, end);
			for (Line line : lines) {
				int y = start + line.y() - scroll;
				if (y + 10 > start && y < end) g.text(font, line.text(), line.x(), y, line.color());
			}
			g.endClip();
			if (maxScroll > 0) {
				int thumb = Math.max(8, viewportHeight() * viewportHeight() / (viewportHeight() + maxScroll));
				int y = start + (viewportHeight() - thumb) * scroll / maxScroll;
				g.fill(right - 9, start, right - 7, end, border());
				g.fill(right - 9, y, right - 7, y + thumb, accent());
			}
		}
		if (!status.isEmpty()) g.textWithWordWrap(font, Component.literal(status), contentX, bottom - 54, w, statusColor);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
