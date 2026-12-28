package ru.gasada.cndlchatplus;

import static ru.gasada.cndlchatplus.ThemeTokens.*;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;

public final class ChatTabBar {
	private static final int TEXT_HEIGHT = 9;
	private static final int LEFT = 2;
	private static final int TAB_LAYOUT_GAP = 2;
	private static final int SEARCH_ROW_HEIGHT = 18;
	private static final int PAGE_BUTTON_WIDTH = 12;
	// vanilla: нижняя граница чата = screenHeight - 40, а не у input-строки
	private static final int BOTTOM_MARGIN = 40;
	private static final String SEARCH_HINT = "Ctrl+F - поиск";
	private static final String BOOKMARKS = "Заметки";
	private static final String DIALOGS = "Мессенджер";
	private static final String MAIL = "Почта";
	private static ChatTabDefinition pressed;
	private static int page;
	private static int lastOverflowWidth = -1;
	private static List<ChatTabDefinition> lastDefinitions = List.of();
	private static List<Integer> lastPageStarts = List.of();
	private static ChatTabDefinition lastActive;

	static void registerDrag() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (!(screen instanceof net.minecraft.client.gui.screens.ChatScreen)) return;
			pressed = null;
			ScreenMouseEvents.afterMouseDrag(screen).register((owner, event, dx, dy, consumed) -> {
				if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || pressed == null) return consumed;
				var tabs = CndlChatPlusClient.CHAT_TABS;
				if (tabs == null || !tabs.enabled() || !CndlChatPlusClient.CONNECTION_GATE.active()) return consumed;
				var bar = layout(client.font, tabs, owner.width, barBottom(client, owner.height));
				if (entered(bar.previous(), event.x(), event.y(), dx, dy)) page--;
				if (entered(bar.next(), event.x(), event.y(), dx, dy)) page++;
				return true;
			});
			ScreenMouseEvents.afterMouseRelease(screen).register((owner, event, consumed) -> {
				if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || pressed == null) return consumed;
				var source = pressed;
				pressed = null;
				var tabs = CndlChatPlusClient.CHAT_TABS;
				if (tabs == null || !tabs.enabled() || !CndlChatPlusClient.CONNECTION_GATE.active()) return consumed;
				var bar = layout(client.font, tabs, owner.width, barBottom(client, owner.height));
				for (TabRect rect : bar.tabs()) {
					if (!rect.contains(event.x(), event.y())) continue;
					if (!rect.definition().equals(source)) {
						var config = CndlChatPlusClient.CONFIG;
						var original = config.chatTabOrder;
						config.chatTabOrder = tabs.movedOrder(config, source, rect.definition());
						if (ConfigManager.saveGlobalSettings(config)) tabs.reloadConfig(config);
						else {
							config.chatTabOrder = original;
							var error = net.minecraft.network.chat.Component.literal("Не удалось сохранить порядок вкладок");
							tabs.showLocalNotice(error);
							ChatAccess.addMessage(ChatAccess.chat(client), error);
						}
					} else if (source.builtIn() == ChatTab.PRIVATE && tabs.activeDefinition().builtIn() == ChatTab.PRIVATE) {
						ClientUi.setScreen(client, new DialogScreen(owner));
					} else tabs.selectTab(source, client);
					return true;
				}
				return consumed;
			});
		});
	}

	private static boolean entered(ControlRect arrow, double x, double y, double dx, double dy) {
		return arrow != null && arrow.active() && arrow.contains(x, y) && !arrow.contains(x - dx, y - dy);
	}

	private ChatTabBar() {
	}

	record TabRect(ChatTabDefinition definition, int x0, int y0, int x1, int y1) {
		boolean contains(double x, double y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}
	}

	private record BarLayout(List<TabRect> tabs, ControlRect previous, ControlRect next) { }

	private record ControlRect(int x0, int y0, int x1, int y1, boolean active) {
		private boolean contains(double x, double y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}
	}

	private static int barBottom(Minecraft minecraft, int screenHeight) {
		ChatTabFilterAccess access = (ChatTabFilterAccess) ChatAccess.chat(minecraft);
		int chatHeight = (int) Math.ceil(access.gasada$chatHeight() * access.gasada$chatScale());
		int chatTop = screenHeight - BOTTOM_MARGIN - chatHeight;
		return Math.max(chatTop - 2, barHeight() + Math.max(SEARCH_ROW_HEIGHT, barHeight()) + 4);
	}

	public static int searchBoxY(Minecraft minecraft, int screenHeight) {
		return Math.max(2, barBottom(minecraft, screenHeight) - barHeight() - 20 - Math.max(0, barHeight() - SEARCH_ROW_HEIGHT) / 2);
	}

	public static int searchBoxWidth(Font font, int screenWidth) {
		return Math.clamp(screenWidth - toolsWidth(font, screenWidth) - 8, 40, 240);
	}

	private static int toolsWidth(Font font, int width) {
		int preferred = scaled(font.width(BOOKMARKS)) + scaled(font.width(DIALOGS + " 99+"))
				+ scaled(font.width(MAIL)) + 6 * chatIndent() + 2 * TAB_LAYOUT_GAP;
		return Math.min(preferred, Math.max(0, width - Math.max(48, font.width(SEARCH_HINT) + 10)));
	}

	static List<Integer> pageStarts(List<Integer> widths, int availableWidth) {
		List<Integer> starts = new ArrayList<>();
		for (int index = 0; index < widths.size();) {
			starts.add(index);
			int used = 0;
			do {
				int next = widths.get(index) + (used == 0 ? 0 : TAB_LAYOUT_GAP);
				if (used > 0 && used + next > availableWidth) break;
				used += next;
				index++;
			} while (index < widths.size());
		}
		return starts;
	}

	static int pageContaining(List<Integer> starts, int itemCount, int itemIndex, int currentPage) {
		int clamped = Math.max(0, Math.min(currentPage, starts.size() - 1));
		if (itemIndex < 0 || itemIndex >= itemCount || starts.isEmpty()) return clamped;
		int end = clamped + 1 < starts.size() ? starts.get(clamped + 1) : itemCount;
		if (itemIndex >= starts.get(clamped) && itemIndex < end) return clamped;
		for (int candidate = 0; candidate < starts.size(); candidate++) {
			end = candidate + 1 < starts.size() ? starts.get(candidate + 1) : itemCount;
			if (itemIndex >= starts.get(candidate) && itemIndex < end) return candidate;
		}
		return clamped;
	}

	static boolean isActive(ChatTabDefinition active, ChatTabDefinition candidate) {
		return active.equals(candidate);
	}

	private static BarLayout layout(Font font, ChatTabController tabs, int screenWidth, int barBottom) {
		List<TabRect> rects = new ArrayList<>();
		List<ChatTabDefinition> definitions = tabs.definitions();
		int y0 = barBottom - barHeight();
		int x = LEFT;
		if (definitions.isEmpty()) return new BarLayout(rects, null, null);
		List<Integer> widths = definitions.stream().map(definition -> tabWidth(font, tabs, definition)).toList();
		int totalWidth = widths.stream().mapToInt(Integer::intValue).sum() + TAB_LAYOUT_GAP * (widths.size() - 1);
		if (totalWidth <= screenWidth - LEFT * 2) {
			page = 0;
			rememberLayout(definitions, tabs.activeDefinition(), -1, List.of());
			for (int index = 0; index < definitions.size(); index++) {
				int width = widths.get(index);
				rects.add(new TabRect(definitions.get(index), x, y0, x + width, barBottom));
				x += width + TAB_LAYOUT_GAP;
			}
			return new BarLayout(rects, null, null);
		}
		if (definitions.size() == 1) {
			int width = Math.min(widths.getFirst(), screenWidth - LEFT * 2);
			rects.add(new TabRect(definitions.getFirst(), x, y0, x + width, barBottom));
			rememberLayout(definitions, tabs.activeDefinition(), -1, List.of());
			return new BarLayout(rects, null, null);
		}

		int allWidth = widths.getFirst();
		rects.add(new TabRect(definitions.getFirst(), x, y0, x + allWidth, barBottom));
		x += allWidth + TAB_LAYOUT_GAP;
		ControlRect previous = new ControlRect(x, y0, x + PAGE_BUTTON_WIDTH, barBottom, false);
		x += PAGE_BUTTON_WIDTH + TAB_LAYOUT_GAP;
		int availableWidth = Math.max(1, screenWidth - LEFT - x - PAGE_BUTTON_WIDTH - TAB_LAYOUT_GAP);
		List<Integer> customWidths = widths.subList(1, widths.size());
		List<Integer> starts = pageStarts(customWidths, availableWidth);
		page = Math.max(0, Math.min(page, starts.size() - 1));
		ChatTabDefinition active = tabs.activeDefinition();
		boolean layoutChanged = availableWidth != lastOverflowWidth || !definitions.equals(lastDefinitions)
				|| !starts.equals(lastPageStarts) || !active.equals(lastActive);
		if (layoutChanged) page = pageContaining(starts, customWidths.size(), definitions.indexOf(active) - 1, page);
		rememberLayout(definitions, active, availableWidth, starts);
		int start = starts.get(page);
		int end = page + 1 < starts.size() ? starts.get(page + 1) : customWidths.size();
		for (int index = start; index < end; index++) {
			int width = Math.min(customWidths.get(index), availableWidth);
			rects.add(new TabRect(definitions.get(index + 1), x, y0, x + width, barBottom));
			x += width + TAB_LAYOUT_GAP;
		}
		previous = new ControlRect(previous.x0(), previous.y0(), previous.x1(), previous.y1(), page > 0);
		ControlRect next = new ControlRect(screenWidth - LEFT - PAGE_BUTTON_WIDTH, y0,
				screenWidth - LEFT, barBottom, page + 1 < starts.size());
		return new BarLayout(rects, previous, next);
	}

	private static void rememberLayout(List<ChatTabDefinition> definitions, ChatTabDefinition active,
			int overflowWidth, List<Integer> pageStarts) {
		lastDefinitions = definitions;
		lastPageStarts = List.copyOf(pageStarts);
		lastActive = active;
		lastOverflowWidth = overflowWidth;
	}

	private static int tabWidth(Font font, ChatTabController tabs, ChatTabDefinition definition) {
		int unread = definition.builtIn() == ChatTab.ALL ? 0 : tabs.unread(definition);
		int textWidth = scaledTextWidth(font.width(definition.displayName()));
		if (unread > 0) textWidth += scaledTextWidth(font.width(" " + unread));
		return textWidth + chatIndent() * 2;
	}

	public static void render(CompatGraphics graphics, Font font, ChatTabController tabs,
			int screenWidth, int screenHeight, int mouseX, int mouseY, Minecraft minecraft) {
		BarLayout layout = layout(font, tabs, screenWidth, barBottom(minecraft, screenHeight));
		for (TabRect rect : layout.tabs()) {
			boolean activeTab = isActive(tabs.activeDefinition(), rect.definition());
			boolean hovered = rect.contains(mouseX, mouseY);
			graphics.roundedRect(rect.x0(), rect.y0(), rect.x1(), rect.y1(), safeRadiusMedium(),
					activeTab || rect.definition().equals(pressed) ? safeBorderWidth() : 0, chatTabOutline(),
					hovered ? chatTabBackgroundHover() : chatTabBackground());
			float scale = textScale();
			int innerWidth = Math.max(0, (int) Math.floor((rect.x1() - rect.x0() - chatIndent() * 2) / scale));
			int unread = rect.definition().builtIn() == ChatTab.ALL ? 0 : tabs.unread(rect.definition());
			String displayName = rect.definition().displayName();
			String badge = unread > 0 ? " " + unread : "";
			if (font.width(displayName + badge) <= innerWidth) {
				renderTabText(graphics, font, displayName, rect.x0() + chatIndent(), rect.y0(),
						activeTab ? chatTabTextActive() : chatTabText(), scale);
				if (unread > 0) {
					renderTabText(graphics, font, badge, unreadBadgeX(rect.x0() + chatIndent(), font.width(displayName)),
							rect.y0(), chatBadge(), scale);
				}
			} else {
				renderTabText(graphics, font, font.plainSubstrByWidth(displayName + badge, innerWidth),
						rect.x0() + chatIndent(), rect.y0(), activeTab ? chatTabTextActive() : chatTabText(), scale);
			}
		}
		renderControl(graphics, font, layout.previous(), "<", mouseX, mouseY);
		renderControl(graphics, font, layout.next(), ">", mouseX, mouseY);
		if (pressed != null && layout.tabs().stream().noneMatch(rect ->
				rect.definition().equals(pressed) && rect.contains(mouseX, mouseY))) {
			int w = font.width(pressed.displayName()) + 10;
			int x = Math.clamp(mouseX - w / 2, 0, Math.max(0, screenWidth - w));
			int y = Math.max(0, mouseY - 19);
			graphics.roundedFill(x, y, x + w, y + 15, safeRadiusSmall(), surfaceHover());
			graphics.text(font, pressed.displayName(), x + 5, y + 3, accentSoft());
		}
	}

	private static int barHeight() {
		return scaled(TEXT_HEIGHT) + tabHeight() - TEXT_HEIGHT;
	}

	private static float textScale() {
		ResponderConfig config = CndlChatPlusClient.CONFIG;
		int percent = config == null || config.chatTabTextScalePercent == null ? 100
				: config.chatTabTextScalePercent;
		return percent / 100F;
	}

	private static int scaled(int value) {
		return (int) Math.ceil(value * textScale());
	}

	static int scaledTextWidth(int width) {
		return scaled(width);
	}

	static int unreadBadgeX(int textX, int displayNameWidth) {
		return textX + scaledTextWidth(displayNameWidth);
	}

	private static void renderTabText(CompatGraphics graphics, Font font, String text, int x, int tabTop,
			int color, float scale) {
		graphics.pushPose();
		graphics.translatePose(x, tabTop + (barHeight() - (int) Math.ceil(TEXT_HEIGHT * scale)) / 2F);
		graphics.scalePose(scale);
		graphics.text(font, text, 0, 0, color);
		graphics.popPose();
	}

	private static void renderControl(CompatGraphics graphics, Font font, ControlRect rect, String label,
			int mouseX, int mouseY) {
		if (rect == null) return;
		graphics.roundedFill(rect.x0(), rect.y0(), rect.x1(), rect.y1(), safeRadiusMedium(),
				rect.active() && rect.contains(mouseX, mouseY) ? chatTabBackgroundHover() : chatTabBackground());
		graphics.text(font, label, rect.x0() + 3, rect.y0() + 2,
				rect.active() ? chatTabTextActive() : chatTabText());
	}

	static BookmarkRect searchHintRect(ChatSearchState search, int width, int y) {
		if (search == null || !search.enabled() || search.active()) return null;
		return new BookmarkRect(LEFT, y, 6 + width, y + SEARCH_ROW_HEIGHT);
	}

	public static boolean hitSearchHint(ChatSearchState search, Font font, int y, double mouseX, double mouseY) {
		var rect = searchHintRect(search, font.width(SEARCH_HINT), y);
		return rect != null && rect.contains(mouseX, mouseY);
	}

	public static void renderSearchHint(CompatGraphics graphics, Font font, ChatSearchState search,
			int screenHeight, int mouseX, int mouseY, Minecraft minecraft) {
		var rect = searchHintRect(search, font.width(SEARCH_HINT), searchBoxY(minecraft, screenHeight));
		if (rect == null) return;
		graphics.text(font, SEARCH_HINT, rect.x0() + 4, rect.y0() + 5,
				rect.contains(mouseX, mouseY) ? chatTabTextActive() : chatTabText());
	}

	public static void renderBookmarks(CompatGraphics graphics, Font font, int screenWidth,
			int screenHeight, int mouseX, int mouseY, Minecraft minecraft) {
		var tools = tools(font, screenWidth, screenHeight, minecraft);
		int unread = CndlChatPlusClient.DIALOGS.totalUnread();
		String badge = unread == 0 ? "" : unread > 99 ? " 99+" : " " + unread;
		drawTool(graphics, font, tools.dialogs(), DIALOGS, badge, mouseX, mouseY);
		drawTool(graphics, font, tools.mail(), MAIL, "", mouseX, mouseY);
		if (CndlChatPlusClient.CHAT_BOOKMARKS != null) {
			drawTool(graphics, font, tools.bookmarks(), BOOKMARKS, "", mouseX, mouseY);
		}
	}

	private static void drawTool(CompatGraphics graphics, Font font, BookmarkRect rect, String label,
			String badge, int mouseX, int mouseY) {
		graphics.roundedRect(rect.x0(), rect.y0(), rect.x1(), rect.y1(), safeRadiusMedium(),
				safeBorderWidth(), rect.contains(mouseX, mouseY) ? chatTabOutline() : border(),
				rect.contains(mouseX, mouseY) ? chatTabBackgroundHover() : chatTabBackground());
		int w = rect.x1() - rect.x0();
		int padding = Math.min(chatIndent(), w / 10);
		int length = font.width(label + badge);
		float scale = Math.min(textScale(), (w - padding * 2) / (float) Math.max(1, length));
		int x = rect.x0() + (w - Math.round(scale * length)) / 2;
		renderTabText(graphics, font, label, x, rect.y0(), chatTabTextActive(), scale);
		if (!badge.isEmpty()) {
			renderTabText(graphics, font, badge, x + Math.round(font.width(label) * scale), rect.y0(), chatBadge(), scale);
		}
	}

	public static boolean clickBookmarks(Screen parent, Font font, int screenWidth, int screenHeight,
			double mouseX, double mouseY, Minecraft minecraft) {
		var tools = tools(font, screenWidth, screenHeight, minecraft);
		if (tools.dialogs().contains(mouseX, mouseY)) {
			ClientUi.setScreen(minecraft, new DialogScreen(parent));
			return true;
		}
		if (tools.mail().contains(mouseX, mouseY)) {
			ClientUi.setScreen(minecraft, new MailScreen(parent));
			return true;
		}
		if (CndlChatPlusClient.CHAT_BOOKMARKS == null || !tools.bookmarks().contains(mouseX, mouseY)) return false;
		ClientUi.setScreen(minecraft, new ChatBookmarksScreen(parent, CndlChatPlusClient.CHAT_BOOKMARKS));
		return true;
	}

	record Tools(BookmarkRect bookmarks, BookmarkRect dialogs, BookmarkRect mail) { }

	private static Tools tools(Font font, int screenWidth, int screenHeight, Minecraft minecraft) {
		ChatSearchState search = CndlChatPlusClient.CHAT_SEARCH;
		var area = bookmarkRect(search != null && search.enabled() && !search.active(), font.width(SEARCH_HINT),
				searchBoxWidth(font, screenWidth), toolsWidth(font, screenWidth),
				screenWidth, searchBoxY(minecraft, screenHeight), barHeight());
		return splitTools(area, scaled(font.width(BOOKMARKS)) + 2 * chatIndent(),
				scaled(font.width(DIALOGS + " 99+")) + 2 * chatIndent(), scaled(font.width(MAIL)) + 2 * chatIndent());
	}

	static Tools splitTools(BookmarkRect area, int bookmarks, int dialogs, int mail) {
		int available = Math.max(0, area.x1() - area.x0() - 2 * TAB_LAYOUT_GAP);
		int total = bookmarks + dialogs + mail;
		int first = area.x0() + available * bookmarks / total;
		int last = area.x1() - available * mail / total;
		return new Tools(new BookmarkRect(area.x0(), area.y0(), first, area.y1()),
				new BookmarkRect(first + TAB_LAYOUT_GAP, area.y0(), last - TAB_LAYOUT_GAP, area.y1()),
				new BookmarkRect(last, area.y0(), area.x1(), area.y1()));
	}

	static BookmarkRect bookmarkRect(boolean searchHintVisible, int searchHintWidth, int searchBoxWidth,
			int preferredWidth, int screenWidth, int rowY, int height) {
		int width = Math.min(preferredWidth, Math.max(0, screenWidth - LEFT * 2));
		int preferredX = searchHintVisible ? 6 + searchHintWidth + TAB_LAYOUT_GAP : searchBoxWidth + 6;
		int x = Math.max(LEFT, Math.min(preferredX, screenWidth - LEFT - width));
		int y = rowY + (SEARCH_ROW_HEIGHT - height) / 2;
		return new BookmarkRect(x, y, x + width, y + height);
	}

	record BookmarkRect(int x0, int y0, int x1, int y1) {
		boolean contains(double x, double y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}
	}

	public static boolean click(ChatTabController tabs, Font font, int screenWidth, int screenHeight,
			double mouseX, double mouseY, Minecraft minecraft) {
		BarLayout layout = layout(font, tabs, screenWidth, barBottom(minecraft, screenHeight));
		if (layout.previous() != null && layout.previous().active() && layout.previous().contains(mouseX, mouseY)) {
			page--;
			return true;
		}
		if (layout.next() != null && layout.next().active() && layout.next().contains(mouseX, mouseY)) {
			page++;
			return true;
		}
		for (TabRect rect : layout.tabs()) {
			if (rect.contains(mouseX, mouseY)) {
				pressed = rect.definition();
				return true;
			}
		}
		return false;
	}
}
