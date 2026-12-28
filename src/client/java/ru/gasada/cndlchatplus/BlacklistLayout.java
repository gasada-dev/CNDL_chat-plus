package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

record BlacklistLayout(int x, int width, int height) {
	int left() { return x + 14; }
	int column() { return (width - 48) / 2; }
	int right() { return left() + column() + 20; }
	int fieldX() { return wide() ? left() + 182 : left(); }
	int fieldWidth() { return right() + column() - fieldX(); }
	int fieldY() { return wide() ? 46 : 72; }
	int actionY() { return fieldY() + 27; }
	boolean wide() { return width >= 500; }
	int headingY(boolean words) { return words ? actionY() + 3 : actionY() + 48; }
	int listY(boolean words) { return headingY(words) + 15; }
	int rows(boolean words) { return Math.max(1, (height - 58 - listY(words)) / 22); }

	void draw(CompatGraphics g, Font font, boolean words, int count, boolean suggestions) {
		int y = actionY();
		int column = column();
		g.roundedFill(right() - 6, headingY(words) - 6, right() + column + 6, height - 34,
				safeRadiusLarge(), surfacePressed());
		if (words) {
			g.text(font, "Как работает фильтр", left(), y + 3, accentSoft());
			g.textWithWordWrap(font, Component.literal("Регистр не важен."),
					left(), y + 20, column, textMuted());
			g.textWithWordWrap(font, Component.literal("Знак * заменяет любой текст. Например, «Продам*» скроет «Продам шалкер»."),
					left(), y + (column < 180 ? 55 : 48), column, textMuted());
		} else {
			g.textWithWordWrap(font, Component.literal("Отправит команду на сервер."), left(), y + 25, column, textMuted());
			g.textWithWordWrap(font, Component.literal("Скроет сообщения только у вас."), right(), y + 25, column, textMuted());
			g.text(font, column >= 215 ? "В сети · нажмите на ник" : "В сети · выбор ника", left(), headingY(false), accentSoft());
			if (!suggestions) g.text(font, "Нет совпадений", left(), listY(false) + 5, textMuted());
		}
		String label = words ? "Фильтры" : "Скрыто в Discord";
		g.text(font, font.plainSubstrByWidth(label + " · " + count, column), right(), headingY(words), accentSoft());
		if (count == 0) g.text(font, "Список пуст", right(), listY(words) + 5, textMuted());
	}
}
