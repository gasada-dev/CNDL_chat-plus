package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

final class ResponderScreenTest {
	@Test
	void blacklistKeepsInputListsAndPagingSeparateAtCompactAndWideSizes() {
		for (int width : new int[] {300, 499, 500, 700}) {
			for (int height : new int[] {240, 320, 533}) {
				var layout = new BlacklistLayout(10, width, height);
				assertTrue(layout.fieldY() >= 66 || layout.fieldX() >= layout.left() + 170);
				assertTrue(layout.fieldWidth() - 71 >= 100);
				for (boolean words : new boolean[] {true, false}) {
					assertTrue(layout.rows(words) > 0);
					assertTrue(layout.listY(words) + layout.rows(words) * 22 <= height - 56);
				}
				assertTrue(layout.listY(false) + (layout.rows(false) + 1) * 22 <= height - 33);
			}
		}
	}

	@Test
	void friendsAndTeleportControlsLeaveRoomForStatusAndPaging() {
		for (int height : new int[] {240, 299, 300, 359, 360, 533}) {
			var layout = new FriendsLayout(10, 300, height);
			int statusY = height - 53;
			assertTrue(layout.rows() > 0);
			assertTrue(layout.listTop() + layout.rows() * layout.stride() <= statusY);
			int lastActionBottom = layout.actionY(4) + ThemeTokens.FIELD_HEIGHT;
			assertTrue(lastActionBottom <= (layout.spacious() ? layout.footer() - 29 : statusY));
			assertTrue(statusY + 9 <= layout.footer());
		}
	}

	@Test
	void offlineFriendDoesNotShowStaleOnlineStatus() {
		assertEquals(FriendRowButton.presence(false, "нет данных"), FriendRowButton.presence(false, "Онлайн"));
		assertTrue(FriendRowButton.presence(false, "вчера в 12:30").contains("12:30"));
	}

	@Test
	void refreshesWhenUnequalLastSeenMapsHaveTheSameHash() {
		Map<String, String> previous = Map.of("Alice", "Aa");
		Map<String, String> current = Map.of("Alice", "BB");

		assertTrue(ResponderScreen.friendStateChanged(Set.of(), Set.of(), current, previous));
	}
}
