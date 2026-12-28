package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;

final class MailScreen extends CompatScreen {
	private final PlayerSuggestionProvider provider = new PlayerSuggestionProvider();
	private final List<Button> suggestions = new ArrayList<>();
	private int panelHeight;
	private final Screen parent;
	private final boolean replying;
	private final VanillaBoxConnectionGate.State session = CndlChatPlusClient.CONNECTION_GATE.state();
	private String recipient = "";
	private String message = "";
	private String error = "";
	private int left;
	private int top;
	private int inner;

	MailScreen(Screen parent) {
		super(Component.literal("Почта"));
		this.parent = parent;
		replying = parent instanceof MailInboxScreen;
	}

	MailScreen(Screen parent, String sender) {
		this(parent);
		recipient = sender;
	}

	@Override
	protected void init() {
		inner = Math.min(360, width - 48);
		left = (width - inner) / 2;
		int rows = height >= 270 ? 2 : 1;
		panelHeight = (replying ? 160 : 196) + rows * 24;
		top = (height - panelHeight) / 2;
		int right = left + inner;
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(right - 56, top + 7, 56, FIELD_HEIGHT).build());
		if (!replying) addMailboxActions(right);
		addComposer(right, rows);
	}

	private void addMailboxActions(int right) {
		addRenderableWidget(StyledButton.create(Component.literal("Входящие"), ignored -> {
			if (!available()) return;
			var result = CndlChatPlusClient.SERVER_COMMANDS.readMail();
			error = result.errorMessage();
			if (result.success()) ClientUi.setScreen(minecraft, new MailInboxScreen(this));
		}).bounds(left, top + 35, inner - 100, FIELD_HEIGHT).build());
		addRenderableWidget(new StyledButton(right - 94, top + 35, 94, FIELD_HEIGHT,
				Component.literal("Очистить…"), ignored -> confirmClear()) {
			@Override
			void drawButton(CompatGraphics g) {
				int x = getX(), y = getY();
				boolean hover = isHovered() || isFocused();
				g.roundedRect(x, y, x + getWidth(), y + getHeight(), safeRadiusSmall(), safeBorderWidth(),
						ARGB.srgbLerp(hover ? 1F : .55F, border(), danger()),
						ARGB.srgbLerp(hover ? .32F : .14F, surfaceSecondary(), danger()));
				g.centeredText(font, getMessage(), x + getWidth() / 2, y + 6, hover ? text() : danger());
			}
		});
	}

	private void addComposer(int right, int rows) {
		int fieldY = top + (replying ? 50 : 86);
		var player = addRenderableWidget(new StyledEditBox(font, left, fieldY, inner, FIELD_HEIGHT,
				Component.literal("Получатель")));
		player.setMaxLength(PlayerNameValidator.MAX_LENGTH);
		player.setHint(Component.literal("Ник получателя"));
		player.setValue(recipient);
		player.setResponder(value -> {
			recipient = value;
			updateSuggestions();
		});
		int bodyY = fieldY + 26 + rows * 24;
		var body = addRenderableWidget(new StyledEditBox(font, left, bodyY, inner, FIELD_HEIGHT,
				Component.literal("Текст письма")));
		body.setMaxLength(MessageValidator.MAX_MAIL_LENGTH);
		body.setHint(Component.literal("Текст письма"));
		body.setValue(message);
		body.setResponder(value -> message = value);
		suggestions.clear();
		int column = (inner - 6) / 2;
		for (int i = 0; i < rows * 2; i++) {
			suggestions.add(addRenderableWidget(StyledButton.create(Component.empty(), button -> {
				player.setValue(button.getMessage().getString());
				for (Button suggestion : suggestions) suggestion.visible = false;
				setFocused(body);
			}).bounds(left + i % 2 * (column + 6), fieldY + 24 + i / 2 * 24, column, FIELD_HEIGHT).build()));
		}
		if (replying) {
			for (Button suggestion : suggestions) suggestion.visible = false;
		} else {
			updateSuggestions();
		}
		addRenderableWidget(StyledButton.create(Component.literal("Отправить"), ignored -> {
			if (available()) finish(CndlChatPlusClient.SERVER_COMMANDS.mail(recipient.trim(), message.trim()));
		}).bounds(right - 94, bodyY + 26, 94, FIELD_HEIGHT).build());
		setInitialFocus(replying ? body : player);
	}

	private void updateSuggestions() {
		String query = recipient.trim();
		List<String> names = query.isEmpty() ? List.of() : provider.suggest(minecraft, query, suggestions.size() + 1)
				.stream().filter(name -> !name.equals(query)).toList();
		for (int i = 0; i < suggestions.size(); i++) {
			Button button = suggestions.get(i);
			button.visible = i < names.size();
			button.active = button.visible;
			if (button.visible) button.setMessage(Component.literal(names.get(i)));
		}
	}

	boolean current() {
		return session.active() && session == CndlChatPlusClient.CONNECTION_GATE.state()
				&& CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot().isPresent();
	}

	private boolean available() {
		if (current()) return true;
		error = "Почта недоступна. Проверьте подключение к серверу.";
		return false;
	}

	private void confirmClear() {
		if (!available()) return;
		ClientUi.setScreen(minecraft, new ConfirmScreen(confirmed -> {
			ClientUi.setScreen(minecraft, this);
			if (confirmed && available()) finish(CndlChatPlusClient.SERVER_COMMANDS.clearMail());
		}, Component.literal("Очистить почту?"),
				Component.literal("Все письма на сервере будут удалены. Отменить это действие нельзя."),
				Component.literal("Очистить"), Component.literal("Отмена")));
	}

	private void finish(ServerCommandService.CommandResult result) {
		if (!result.success()) {
			error = result.errorMessage();
			return;
		}
		// Server replies can be hidden by a channel filter.
		var tabs = CndlChatPlusClient.CHAT_TABS;
		if (!replying && tabs != null && tabs.enabled()) tabs.selectTab(ChatTab.ALL, minecraft);
		onClose();
	}

	@Override
	protected void renderBackgroundContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(g, width, height);
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(g, left - 12, top, inner + 24, panelHeight);
		g.text(font, "Почта", left, top + 13, text());
		int headingY = top + (replying ? 34 : 70);
		g.text(font, replying ? "Ответ на письмо" : "Новое письмо", left, headingY, accentSoft());
		if (recipient.isBlank()) g.text(font, "Начните вводить ник для поиска", left, headingY + 46, textMuted());
		g.text(font, message.length() + " / " + MessageValidator.MAX_MAIL_LENGTH, left, top + panelHeight - 52, textMuted());
		if (!error.isEmpty()) g.textWithWordWrap(font, Component.literal(error), left, top + panelHeight - 31, inner, danger());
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
