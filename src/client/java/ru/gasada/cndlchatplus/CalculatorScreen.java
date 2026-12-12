package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class CalculatorScreen extends CompatScreen {
	private static final String[] KEYS = {
			"C", "(", ")", "←", "÷",
			"7", "8", "9", "×", "√",
			"4", "5", "6", "−", "^",
			"1", "2", "3", "+", "%",
			"0", ",", "π", "Копия", "="
	};
	private static final int PANEL_HEIGHT = 192;
	private EditBox input;
	private String status = "";
	private boolean error;
	private boolean resultShown;
	private int left;
	private int top;
	private int panelWidth;

	CalculatorScreen() {
		super(Component.literal("Калькулятор"));
	}

	@Override
	protected void init() {
		String previous = input == null ? "" : input.getValue();
		panelWidth = Math.min(256, width - 12);
		left = (width - panelWidth) / 2;
		top = (height - PANEL_HEIGHT) / 2;
		input = new StyledEditBox(font, left + 10, top + 24, panelWidth - 20, FIELD_HEIGHT,
				Component.literal("Выражение"));
		input.setMaxLength(Calculator.MAX_LENGTH);
		input.setValue(previous);
		input.setResponder(value -> {
			status = "";
			resultShown = false;
		});
		addRenderableWidget(input);
		setInitialFocus(input);

		int step = (panelWidth - 16) / 5;
		for (int i = 0; i < KEYS.length; i++) {
			String key = KEYS[i];
			addRenderableWidget(StyledButton.create(Component.literal(key), ignored -> press(key))
					.bounds(left + 10 + i % 5 * step, top + 66 + i / 5 * 24, step - 4, FIELD_HEIGHT).build());
		}
		addRenderableWidget(StyledButton.create(Component.literal("×"), ignored -> onClose())
				.bounds(left + panelWidth - 28, top + 4, 18, 16).build());
	}

	private void press(String key) {
		switch (key) {
			case "C" -> input.setValue("");
			case "←" -> input.deleteChars(-1);
			case "Копия" -> {
				if (input.getValue().isBlank()) return;
				minecraft.keyboardHandler.setClipboard(input.getValue());
				status = "Скопировано";
				error = false;
			}
			case "=" -> {
				String expression = input.getValue();
				try {
					input.setValue(Calculator.evaluate(expression));
					status = expression + " =";
					error = false;
					resultShown = true;
				} catch (IllegalArgumentException invalid) {
					status = invalid.getMessage();
					error = true;
				}
			}
			default -> {
				prepareInput(key.codePointAt(0));
				input.insertText(key);
			}
		}
	}

	private void prepareInput(int symbol) {
		if (resultShown && "0123456789.,(√πsp".indexOf(symbol) >= 0) input.setValue("");
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (input.isMouseOver(event.x(), event.y())) resultShown = false;
		boolean handled = super.mouseClicked(event, doubleClick);
		setFocused(input);
		return handled;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == InputConstants.KEY_LEFT || event.key() == InputConstants.KEY_RIGHT
				|| event.key() == InputConstants.KEY_HOME || event.key() == InputConstants.KEY_END) {
			resultShown = false;
		}
		if (input.isFocused() && (event.key() == InputConstants.KEY_RETURN
				|| event.key() == InputConstants.KEY_NUMPADENTER)) {
			press("=");
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (event.codepoint() == '=') {
			press("=");
			return true;
		}
		if (input.isFocused()) prepareInput(event.codepoint());
		return super.charTyped(event);
	}

	@Override
	protected void renderContent(CompatGraphics graphics, int mouseX, int mouseY, float delta) {
		ScreenChrome.drawPanel(graphics, left, top, panelWidth, PANEL_HEIGHT);
		graphics.centeredText(font, title, width / 2, top + 8, text());
		graphics.text(font, font.plainSubstrByWidth(status, panelWidth - 20), left + 10, top + 51,
				error ? danger() : textMuted());
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
