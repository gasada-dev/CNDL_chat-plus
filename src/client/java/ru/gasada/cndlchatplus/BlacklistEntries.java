package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

final class BlacklistEntries {
	private final BlacklistLayout layout;
	private final boolean words;
	private final int pageSize;
	private final List<Button> rows = new ArrayList<>();
	private Button previous;
	private Button next;
	private int page;

	BlacklistEntries(BlacklistLayout layout, boolean words) {
		this.layout = layout;
		this.words = words;
		pageSize = layout.rows(words);
	}

	void add(String value, Button.OnPress remove) {
		int y = layout.listY(words) + rows.size() % pageSize * 22;
		var row = new StyledButton(layout.right() + layout.column() - 22, y, 22, FIELD_HEIGHT,
				Component.literal("×"), remove) {
			@Override
			void drawButton(CompatGraphics g) {
				var font = Minecraft.getInstance().font;
				int available = layout.column() - 27;
				String label = font.width(value) <= available ? value
						: font.plainSubstrByWidth(value, available - font.width("…")) + "…";
				g.text(font, label, layout.right(), getY() + 6, text());
				g.centeredText(font, "×", getX() + 11, getY() + 6, isHovered() || isFocused() ? danger() : textMuted());
			}
		};
		row.setTooltip(Tooltip.create(Component.literal((words ? "Удалить фильтр «" : "Снова показывать сообщения «") + value + "»")));
		rows.add(row);
	}

	List<Button> buttons() {
		if (rows.size() <= pageSize) return rows;
		int y = layout.height() - 56;
		previous = new StyledButton(layout.right(), y, 24, FIELD_HEIGHT, Component.literal("<"), ignored -> show(page - 1)) {
			@Override
			void drawButton(CompatGraphics g) {
				super.drawButton(g);
				g.centeredText(Minecraft.getInstance().font, (page + 1) + " / " + (Pagination.maxPage(rows.size(), pageSize) + 1),
						layout.right() + layout.column() / 2, getY() + 6, textMuted());
			}
		};
		next = StyledButton.create(Component.literal(">"), ignored -> show(page + 1))
				.bounds(layout.right() + layout.column() - 24, y, 24, FIELD_HEIGHT).build();
		show(0);
		List<Button> all = new ArrayList<>(rows);
		all.add(previous);
		all.add(next);
		return all;
	}

	private void show(int target) {
		page = Pagination.clampPage(target, rows.size(), pageSize);
		for (int i = 0; i < rows.size(); i++) rows.get(i).visible = i / pageSize == page;
		previous.active = page > 0;
		next.active = page < Pagination.maxPage(rows.size(), pageSize);
	}
}
