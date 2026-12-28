package ru.gasada.cndlchatplus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

final class MailInboxTest {
	@Test
	void acceptsServerPageWithoutTakingUnrelatedChatOrLaterReplies() {
		var inbox = new MailInbox(100);
		assertTrue(inbox.accept("[10:40]  --- Mail: Player -- Страница 1/1 ---", 110));
		assertFalse(inbox.accept("[10:40] (!) Player » Чтобы очистить почту, введите /mail clear.", 120));
		assertFalse(inbox.accept("У вас 1 новых писем! Введите /mail read для просмотра своей почты.", 125));
		assertTrue(inbox.accept("[2026/01/02 10:31] [Player_1] Привет!", 130));
		assertTrue(inbox.accept("[10:40] [2026/01/02 10:32] [Player_2] Тест [1]  [2]", 140));
		assertTrue(inbox.accept("Чтобы очистить почту, введите /mail clear.", 150));
		assertFalse(inbox.accept("[2026/01/02 10:33] [Other] Тест", 160));
		assertEquals(List.of(new MailInbox.Letter("2026/01/02 10:31", "Player_1", "Привет!"),
				new MailInbox.Letter("2026/01/02 10:32", "Player_2", "Тест [1]  [2]")), inbox.letters());
	}

	@Test
	void repliesUseSenderNotBodyAndNeverTruncateInvalidNames() {
		var inbox = new MailInbox(0);
		assertTrue(inbox.accept("[2026/01/02 10:31] [Player_1] [Other] Тест", 1));
		assertTrue(inbox.accept("[2026/01/02 10:32] [PlayerNameTooLong] Тест", 2));
		var letters = inbox.letters();
		assertTrue(letters.getFirst().canReply());
		assertEquals("Player_1", letters.getFirst().sender());
		assertFalse(letters.getLast().canReply());
	}

	@Test
	void emptyMailboxAndTimeoutStopCapture() {
		var empty = new MailInbox(0);
		assertTrue(empty.accept("У вас нет новых писем.", 10));
		assertFalse(empty.waiting(11));
		assertTrue(empty.letters().isEmpty());
		var timeout = new MailInbox(0);
		assertTrue(timeout.waiting(7999));
		assertFalse(timeout.accept("[2026/01/02 10:33] [Player] Тест", 8000));
		assertFalse(timeout.waiting(8000));
	}
}
