package ru.gasada.cndlchatplus;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class MailInbox {
	private static final Pattern TIME = Pattern.compile("^\\[\\d{2}:\\d{2}]\\s*");
	private static final Pattern HEADER = Pattern.compile("--- Mail: .+? -- Страница (\\d+/\\d+) ---");
	private static final Pattern LETTER = Pattern.compile(
			"\\[(\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2})] \\[([^]\\r\\n]+)]\\s*(.*)", Pattern.DOTALL);
	private static final Pattern EMPTY = Pattern.compile(
			"(?iu)(?:у вас нет (?:новых )?(?:писем|почты|сообщений)|ваша почта пуста|почта пуста|you have no mail)[.!]?");
	private final List<Letter> letters = new ArrayList<>();
	private final long started;
	private String page = "";
	private boolean done;

	record Letter(String date, String sender, String body) {
		boolean canReply() {
			return PlayerNameValidator.validate(sender).valid();
		}
	}

	MailInbox(long now) {
		started = now;
	}

	boolean waiting(long now) {
		return !done && now - started < 8_000;
	}

	boolean accept(String raw, long now) {
		if (!waiting(now)) return false;
		String line = TIME.matcher(raw.strip()).replaceFirst("").strip();
		var header = HEADER.matcher(line);
		if (header.matches()) {
			page = header.group(1);
			return true;
		}
		if (EMPTY.matcher(line).matches() || line.startsWith("Чтобы очистить почту, введите /mail clear")) {
			done = true;
			return true;
		}
		var letter = LETTER.matcher(line);
		if (!letter.matches()) return false;
		letters.add(new Letter(letter.group(1), letter.group(2), letter.group(3)));
		return true;
	}

	List<Letter> letters() {
		return List.copyOf(letters);
	}

	String status(long now) {
		if (!letters.isEmpty()) return page.isEmpty() || page.equals("1/1") ? "" : "Страница " + page;
		if (waiting(now)) return "Загружаем письма…";
		return done ? "Нет писем" : "Нет ответа. Откройте входящие ещё раз.";
	}
}
