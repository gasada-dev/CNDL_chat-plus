package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class PrivateDialogsTest {
	@Test
	void directionIsDeterminedFromTheHeaderOnly() {
		assertEquals(new PrivateDialogs.Line("Alex", "Bob -> я » тест", false, 1),
				PrivateDialogs.parse("[12:03] (ЛС) [Alex head]Alex -> я » Bob -> я » тест", "Me", 1));
		assertEquals(new PrivateDialogs.Line("Alex", "текст", true, 2),
				PrivateDialogs.parse("(ЛС) Я -> Alex » текст", "Me", 2));
		assertEquals(new PrivateDialogs.Line("Alex", "текст", true, 3),
				PrivateDialogs.parse("[Me → Alex] текст", "me", 3));
		assertEquals(new PrivateDialogs.Line("Alex", "текст", false, 4),
				PrivateDialogs.parse("[лс] Alex » текст", "Me", 4));
		assertNull(PrivateDialogs.parse("(!) Bob » Alex -> я » текст", "Me", 0));
		assertNull(PrivateDialogs.parse("Alex -> Bob » текст", "Me", 0));
	}

	@Test
	void forwardingQuotesTheAuthorOfEachMessage() {
		var dialogs = new PrivateDialogs();
		dialogs.record("Alice -> я » привет", "Me", 1, true);
		dialogs.record("я -> Alice » ответ", "Me", 2, false);
		var history = dialogs.history("Alice");
		assertEquals("Alice: \"привет\"", history.getFirst().quote("Me"));
		assertEquals("Me: \"ответ\"", history.getLast().quote("Me"));
	}

	@Test
	void searchAddsOnlinePlayersAfterConversationsWithoutCreatingHistory() {
		var dialogs = new PrivateDialogs();
		dialogs.record("Alice -> я » привет", "Me", 1, false);
		dialogs.record("Malik -> я » привет", "Me", 2, false);
		dialogs.record("Alex -> я » привет", "Me", 3, false);
		dialogs.toggleArchive("Alex");
		var online = List.of("Alex", "ALICE", "Alina", "alina", "Al!");
		var pins = Set.of(PrivateDialogs.key("one", "Alice"));
		assertEquals(List.of("Alice", "Malik", "Alina"), dialogs.players("one", pins, " AL ", false, online));
		assertEquals(List.of("Alex"), dialogs.players("one", pins, "al", true, online));
		assertEquals(List.of("Alice", "Malik"), dialogs.players("one", pins, " ", false, online));
		assertTrue(dialogs.history("Alina").isEmpty());
	}

	@Test
	void separatesConversationsAndRestoresWithoutUnreadBadges() {
		var dialogs = new PrivateDialogs();
		dialogs.record("(ЛС) Alice -> я » один", "Me", 1, true);
		dialogs.record("(ЛС) я -> Alice » два", "Me", 2, false);
		dialogs.record("(ЛС) Bob -> я » три", "Me", 3, false);
		assertEquals(0, dialogs.unread("Alice"));
		assertEquals(1, dialogs.unread("bob"));
		assertEquals(2, dialogs.history("ALICE").size());
		var pins = Set.of(PrivateDialogs.key("one", "Alice"), PrivateDialogs.key("two", "Other"));
		assertEquals(List.of("Alice", "Bob"), dialogs.players("one", pins, ""));
		assertEquals(List.of("Alice"), dialogs.players("one", pins, "ALI"));
		assertEquals(1, dialogs.totalUnread());
		dialogs.record("(ЛС) Alice -> я » привет", "Me", 4, false);
		assertEquals(2, dialogs.totalUnread());
		dialogs.read("Bob");
		dialogs.read("bob");
		assertEquals(1, dialogs.totalUnread());
		assertEquals(0, dialogs.unread("Bob"));
		dialogs.record("(ЛС) Bob -> я » четыре", "Me", 4, false);
		assertEquals(3, dialogs.history("Alice").size());
		dialogs.disconnect();
		assertEquals(0, dialogs.totalUnread());
		assertTrue(dialogs.history("Bob").isEmpty());
		assertEquals(0, dialogs.unread("Bob"));
	}

	@Test
	void permanentHistorySurvivesRestartAndClearDoesNotReimportChat(@TempDir Path root) {
		var dialogs = new PrivateDialogs();
		dialogs.connect(root, "one");
		dialogs.record("(ЛС) Alice -> я » старое", "Me", 1, true);
		dialogs.record("(ЛС) я -> Alice » ответ", "Me", 2, false);
		dialogs.tick();
		dialogs.record("(ЛС) Bob -> я » три", "Me", 3, false);
		dialogs.disconnect();

		var reopened = new PrivateDialogs();
		reopened.connect(root, "two");
		assertTrue(reopened.history("Alice").isEmpty());
		reopened.connect(root, "one");
		reopened.record("(ЛС) Alice -> я » старое", "Me", 1, true);
		assertEquals(List.of(new PrivateDialogs.Line("Alice", "старое", false, 1),
				new PrivateDialogs.Line("Alice", "ответ", true, 2)), reopened.history("alice"));
		assertEquals(0, reopened.unread("Bob"));
		reopened.record("(ЛС) Alice -> я » новое", "Me", 4, false);
		reopened.tick();
		assertTrue(reopened.clearConversation("ALICE"));
		assertEquals(0, reopened.totalUnread());
		assertEquals(0, reopened.unread("Alice"));
		reopened.connect(root, "one");
		reopened.record("(ЛС) Alice -> я » старое", "Me", 1, true);
		assertTrue(reopened.history("Alice").isEmpty());
		assertEquals(List.of("Bob"), reopened.players("one", Set.of(), ""));
		reopened.record("(ЛС) Alice -> я » новое", "Me", 5, false);
		reopened.connect(root, "one");
		assertEquals(1, reopened.history("Alice").size());
		assertEquals(5, reopened.history("Alice").getFirst().time());
	}

	@Test
	void archiveFavoritesAndSelectionSurviveRestartWithoutMixingIdenticalMessages(@TempDir Path root) {
		var dialogs = new PrivateDialogs();
		dialogs.connect(root, "one");
		dialogs.record("Alice -> я » привет", "Me", 1, true);
		dialogs.record("Alice -> я » привет", "Me", 1, false);
		dialogs.record("я -> Alice » ответ", "Me", 2, false);
		dialogs.record("Alice -> я » ещё", "Me", 3, false);
		assertEquals(1, dialogs.firstUnread("Alice"));
		dialogs.favorite("Alice", Set.of(1), true);
		dialogs.toggleArchive("Alice");
		dialogs.tick();
		dialogs.connect(root, "one");
		assertTrue(dialogs.players("one", Set.of("one/alice"), "").isEmpty());
		assertEquals(List.of("Alice"), dialogs.players("one", Set.of(), "", true));
		assertTrue(dialogs.delete("Alice", Set.of(0, 2)));
		assertTrue(dialogs.history("Alice").getFirst().favorite());
		dialogs.connect(root, "one");
		assertTrue(dialogs.archived("Alice"));
		dialogs.record("Alice -> я » новое", "Me", 4, false);
		assertFalse(dialogs.archived("Alice"));
		assertTrue(dialogs.restore("Alice"));
		assertEquals(List.of("привет", "привет", "ответ", "ещё", "новое"),
				dialogs.history("Alice").stream().map(PrivateDialogs.Line::text).toList());
		assertEquals(4, dialogs.firstUnread("Alice"));
		assertFalse(dialogs.restore("Alice"));
	}

	@Test
	void trashExpiresPerDeletionAndNeverReimportsOldMessages(@TempDir Path root) {
		var now = new java.util.concurrent.atomic.AtomicLong(100);
		var dialogs = new PrivateDialogs(now::get);
		dialogs.connect(root, "one");
		dialogs.record("Alice -> я » старое", "Me", 1, false);
		assertTrue(dialogs.clearConversation("Alice"));
		now.incrementAndGet();
		dialogs.record("Alice -> я » второе", "Me", 2, false);
		assertTrue(dialogs.clearConversation("Alice"));
		dialogs.connect(root, "two");
		assertTrue(dialogs.deletedPlayers().isEmpty());
		now.set(100 + java.time.Duration.ofDays(7).toMillis());
		dialogs.connect(root, "one");
		assertTrue(dialogs.restore("Alice"));
		assertEquals(1, dialogs.history("Alice").size());
		assertEquals("второе", dialogs.history("Alice").getFirst().text());
		assertTrue(dialogs.clearConversation("Alice"));
		now.addAndGet(java.time.Duration.ofDays(7).toMillis());
		assertFalse(dialogs.restore("Alice"));
		dialogs.connect(root, "one");
		dialogs.record("Alice -> я » старое", "Me", 1, true);
		assertTrue(dialogs.history("Alice").isEmpty());
		assertTrue(dialogs.deletedPlayers().isEmpty());
	}

	@Test
	void failedClearKeepsMessages(@TempDir Path root) throws Exception {
		var dialogs = new PrivateDialogs();
		Path blocked = root.resolve("blocked");
		dialogs.connect(blocked, "one");
		dialogs.record("(ЛС) Alice -> я » текст", "Me", 1, false);
		Files.createFile(blocked);
		assertFalse(dialogs.clearConversation("alice"));
		assertEquals(1, dialogs.history("Alice").size());
		assertEquals(1, dialogs.unread("Alice"));
	}

	@Test
	void brokenRowPreservesOriginalAndOtherConversations(@TempDir Path root) throws Exception {
		var dialogs = new PrivateDialogs();
		dialogs.connect(root, "one");
		dialogs.record("(ЛС) Alice -> я » один", "Me", 1, false);
		dialogs.disconnect();
		Path file;
		try (var paths = Files.walk(root)) {
			file = paths.filter(Files::isRegularFile).findFirst().orElseThrow();
		}
		Files.writeString(file, "{broken", java.nio.file.StandardOpenOption.APPEND);
		byte[] original = Files.readAllBytes(file);
		dialogs.connect(root, "one");
		dialogs.record("(ЛС) Bob -> я » два", "Me", 2, false);
		dialogs.record("(ЛС) Alice -> я » три", "Me", 3, false);
		dialogs.connect(root, "one");
		assertEquals(2, dialogs.history("Alice").size());
		assertEquals(1, dialogs.history("Bob").size());
		try (var files = Files.newDirectoryStream(file.getParent(), "*.bak")) {
			assertArrayEquals(original, Files.readAllBytes(files.iterator().next()));
		}
	}
}
