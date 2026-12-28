package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

final class ResponderUiComponentsTest {
	@Test
	void searchHintOnlyAcceptsClicksWhileVisibleAndStopsBeforeTools() {
		var search = new ChatSearchState(() -> true);
		var hint = ChatTabBar.searchHintRect(search, 80, 10);
		assertTrue(hint.contains(6, 15));
		assertTrue(hint.contains(85.9, 27.9));
		assertFalse(hint.contains(86, 15));
		assertFalse(hint.contains(6, 28));
		search.activate();
		assertNull(ChatTabBar.searchHintRect(search, 80, 10));
		assertNull(ChatTabBar.searchHintRect(new ChatSearchState(() -> false), 80, 10));
	}

	@Test
	void paginationHandlesEmptyBoundaryAndLastPartialPage() {
		assertEquals(0, Pagination.maxPage(0, 5));
		assertEquals(0, Pagination.maxPage(5, 5));
		assertEquals(1, Pagination.maxPage(6, 5));
		assertEquals(2, Pagination.clampPage(99, 11, 5));
		assertEquals(0, Pagination.clampPage(-1, 11, 5));
	}

	@Test
	void suggestionProviderSafelyHandlesAbsentClient() {
		assertTrue(new PlayerSuggestionProvider().suggest(null, "a", 3).isEmpty());
	}

	@Test
	void settingsPagesKeepDescriptionsTogetherAndAdvancePastTallRows() {
		assertEquals(List.of(0, 3), ChatSettingsScreen.pageStarts(List.of(40, 51, 49, 40), 140));
		assertEquals(List.of(0, 2, 3), ChatSettingsScreen.pageStarts(List.of(40, 51, 150, 40), 140));
		assertEquals(List.of(0, 1), ChatSettingsScreen.pageStarts(List.of(150, 40), 140));
	}

	@Test
	void chatTabPagesFitWidthsAndAlwaysAdvancePastOversizedTabs() {
		assertEquals(List.of(0, 2), ChatTabBar.pageStarts(List.of(30, 30, 30), 62));
		assertNotEquals(ChatTabBar.pageStarts(List.of(30, 30, 30), 62),
				ChatTabBar.pageStarts(List.of(30, 36, 30), 62));
		assertEquals(List.of(0, 1), ChatTabBar.pageStarts(List.of(100, 20), 40));
		assertTrue(ChatTabBar.pageStarts(List.of(), 40).isEmpty());
	}

	@Test
	void chatTabUnreadWidthUsesTextScaleForTwoDigitBadges() {
		ResponderConfig previous = CndlChatPlusClient.CONFIG;
		try {
			ResponderConfig config = new ResponderConfig();
			config.chatTabTextScalePercent = 135;
			CndlChatPlusClient.CONFIG = config;

			int label = ChatTabBar.scaledTextWidth(30);
			int badge = ChatTabBar.scaledTextWidth(12);
			assertEquals(41, label);
			assertEquals(17, badge);
			assertEquals(43, ChatTabBar.unreadBadgeX(2, 30));
			assertEquals(List.of(0), ChatTabBar.pageStarts(List.of(label + badge, 30), 90));
		} finally {
			CndlChatPlusClient.CONFIG = previous;
		}
	}

	@Test
	void chatTabOverflowMovesToActivePageAndKeepsCurrentPageWhenItContainsActive() {
		List<Integer> starts = List.of(0, 2, 4);
		assertEquals(1, ChatTabBar.pageContaining(starts, 5, 3, 0));
		assertEquals(1, ChatTabBar.pageContaining(starts, 5, 3, 1));
		assertEquals(2, ChatTabBar.pageContaining(starts, 5, -1, 2));
		assertEquals(2, ChatTabBar.pageContaining(starts, 5, 4, 99));
	}

	@Test
	void chatTabActiveIdentityDoesNotCollideOnSharedId() {
		ChatTabDefinition builtIn = ChatTabDefinition.builtIn(ChatTab.GLOBAL);
		ChatTabDefinition custom = new ChatTabDefinition(builtIn.id(), builtIn.displayName(), null,
				List.of(ChatTabSource.GLOBAL), "");
		assertFalse(ChatTabBar.isActive(builtIn, custom));
	}

	@Test
	void narrowToolbarKeepsMailAfterDialogsInsideSearchRow() {
		var area = ChatTabBar.bookmarkRect(false, 80, 110, 122, 240, 10, 15);
		var tools = ChatTabBar.splitTools(area, 60, 100, 40);
		assertEquals(new ChatTabBar.BookmarkRect(116, 11, 151, 26), tools.bookmarks());
		assertEquals(new ChatTabBar.BookmarkRect(153, 11, 213, 26), tools.dialogs());
		assertEquals(new ChatTabBar.BookmarkRect(215, 11, 238, 26), tools.mail());
	}

	@Test
	void bookmarkPlacementUsesVisibleSearchControlAndClampsToScreen() {
		assertEquals(new ChatTabBar.BookmarkRect(88, 11, 148, 26),
				ChatTabBar.bookmarkRect(true, 80, 200, 60, 300, 10, 15));
		assertEquals(new ChatTabBar.BookmarkRect(206, 11, 266, 26),
				ChatTabBar.bookmarkRect(false, 80, 200, 60, 300, 10, 15));
		assertEquals(new ChatTabBar.BookmarkRect(38, 11, 98, 26),
				ChatTabBar.bookmarkRect(true, 90, 70, 60, 100, 10, 15));
		assertEquals(new ChatTabBar.BookmarkRect(2, 10, 78, 28),
				ChatTabBar.bookmarkRect(false, 80, 200, 120, 80, 10, 18));
	}

	@Test
	void customTabValidationRequiresUniqueNameAndSourceButAllowsOwnName() {
		List<CustomChatTab> tabs = List.of(new CustomChatTab("voice", "ГС чат",
				List.of(ChatTabSource.VOICE), "/gc"));
		var errors = java.util.Arrays.asList(
				ChatTabEditorValidation.error(" ", List.of(ChatTabSource.LOCAL), null, tabs),
				ChatTabEditorValidation.error("Другое", List.of(), null, tabs),
				ChatTabEditorValidation.error("гс ЧАТ", List.of(ChatTabSource.VOICE), null, tabs));
		assertTrue(errors.stream().allMatch(error -> error != null && !error.isBlank()));
		assertEquals(3, errors.stream().distinct().count());
		assertNull(ChatTabEditorValidation.error("ГС чат", List.of(ChatTabSource.VOICE), "voice", tabs));
	}

}
