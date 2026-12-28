package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

final class ForwardScreen extends CompatScreen {
	private final DialogScreen parent;
	private final String text;
	private final VanillaBoxConnectionGate.State session;
	private final PlayerSuggestionProvider provider = new PlayerSuggestionProvider();
	private final List<Button> suggestions = new ArrayList<>();
	private StyledEditBox name;
	private String recipient = "";
	private String error = "";

	ForwardScreen(DialogScreen parent, String text, VanillaBoxConnectionGate.State session) {
		super(Component.literal("Переслать сообщение"));
		this.parent = parent;
		this.text = text;
		this.session = session;
	}

	@Override
	protected void init() {
		int x = width / 2 - 112;
		int y = height / 2;
		name = addRenderableWidget(new StyledEditBox(font, x, y - 40, 224, 20, Component.literal("Получатель")));
		name.setHint(Component.literal("Ник получателя"));
		name.setMaxLength(PlayerNameValidator.MAX_LENGTH);
		name.setValue(recipient);
		suggestions.clear();
		for (int i = 0; i < 4; i++) {
			suggestions.add(addRenderableWidget(StyledButton.create(Component.empty(), this::choose)
					.bounds(x + i % 2 * 114, y - 16 + i / 2 * 24, 110, 20).build()));
		}
		name.setResponder(value -> {
			recipient = value;
			error = "";
			updateSuggestions();
		});
		updateSuggestions();
		setInitialFocus(name);
		addRenderableWidget(StyledButton.create(Component.literal("Предпросмотр"), ignored -> preview())
				.bounds(x, y + 52, 110, 20).build());
		addRenderableWidget(StyledButton.create(Component.literal("Назад"), ignored -> onClose())
				.bounds(x + 114, y + 52, 110, 20).build());
	}

	private void updateSuggestions() {
		String query = recipient.strip();
		List<String> names = query.isEmpty() ? List.of() : provider.suggest(minecraft, query, suggestions.size());
		boolean exact = !names.isEmpty() && names.getFirst().equalsIgnoreCase(query);
		for (int i = 0; i < suggestions.size(); i++) {
			Button button = suggestions.get(i);
			button.visible = button.active = !exact && i < names.size();
			if (button.visible) button.setMessage(Component.literal(names.get(i)));
		}
	}

	private void choose(Button button) {
		name.setValue(button.getMessage().getString());
		setFocused(name);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (name.isFocused() && event.key() == InputConstants.KEY_TAB && !event.hasShiftDown()
				&& suggestions.getFirst().visible) {
			choose(suggestions.getFirst());
			return true;
		}
		return super.keyPressed(event);
	}

	private boolean current() {
		return session.active() && session == CndlChatPlusClient.CONNECTION_GATE.state()
				&& CndlChatPlusClient.VANILLA_BOX_RUNTIME.activeSnapshot().isPresent();
	}

	private void preview() {
		String player = recipient.strip();
		if (!PlayerNameValidator.validate(player).valid() || player.equalsIgnoreCase(minecraft.getUser().getName())) {
			error = "Введите ник другого игрока";
			return;
		}
		ClientUi.setScreen(minecraft, new ConfirmScreen(ok -> {
			if (!current()) { ClientUi.setScreen(minecraft, null); return; }
			if (ok) {
				var result = CndlChatPlusClient.SERVER_COMMANDS.privateMessage(player, text);
				if (result.success()) {
					parent.forwarded();
					onClose();
					return;
				}
				error = result.errorMessage();
			}
			ClientUi.setScreen(minecraft, this);
		}, Component.literal("Переслать игроку " + player + "?"), Component.literal(text),
				Component.literal("Отправить"), Component.literal("Отмена")));
	}

	@Override
	protected void renderContent(CompatGraphics g, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawBackground(g, width, height);
		int y = height / 2;
		ScreenChrome.drawPanel(g, width / 2 - 128, y - 88, 256, 176);
		ScreenChrome.drawHeader(g, font, title, width / 2, y - 77);
		g.text(font, "Введите ник получателя", width / 2 - 112, y - 54, text());
		if (!error.isEmpty()) g.centeredText(font, error, width / 2, y + 35, danger());
		else if (suggestions.getFirst().visible) {
			g.centeredText(font, "Tab — выбрать первый ник", width / 2, y + 35, textMuted());
		}
	}

	@Override public void tick() { if (!current()) ClientUi.setScreen(minecraft, null); }
	@Override public void onClose() { ClientUi.setScreen(minecraft, parent); }
	@Override public boolean isPauseScreen() { return false; }
}
