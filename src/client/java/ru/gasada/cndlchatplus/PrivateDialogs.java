package ru.gasada.cndlchatplus;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.concurrent.CompletableFuture;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class PrivateDialogs {
	private static final Pattern HEADER = Pattern.compile(
			"(?iu)^(?:\\[\\d\\d:\\d\\d]\\s*)?(?:\\(лс\\)|\\[лс]|\\[pm]|\\(pm\\)|личное сообщение)?\\s*"
			+ "\\[?([a-z0-9_]{1,16}|я|вы|мне|вам|ты|тебе)\\s*(?:->|→)\\s*"
			+ "([a-z0-9_]{1,16}|я|вы|мне|вам|ты|тебе)(?:\\s*])?(?:\\s*[»:]\\s*|\\s+)(.+)$");
	private static final Pattern DIRECT = Pattern.compile(
			"(?iu)^(?:\\[\\d\\d:\\d\\d]\\s*)?(?:\\[лс]|\\[pm]|\\(лс\\))\\s*([a-z0-9_]{1,16})\\s*(?:»|:|→)\\s*(.+)$");
	private final Map<String, List<Line>> conversations = new HashMap<>();
	private final Set<String> dirty = new HashSet<>();
	private final Set<String> existing = new HashSet<>();
	private PrivateDialogStore store;
	private CompletableFuture<Set<String>> saving;
	private int retryTicks;
	private boolean failed;
	private final Map<String, Integer> unread = new HashMap<>();
	private int revision;

	record Line(String player, String text, boolean outgoing, long time) { }

	static Line parse(String message, String own, long time) {
		String text = ChatMessageTextSanitizer.stripSyntheticLabels(message).strip();
		var header = HEADER.matcher(text);
		if (header.matches()) {
			boolean outgoing = self(header.group(1), own);
			if (outgoing == self(header.group(2), own)) return null;
			String player = header.group(outgoing ? 2 : 1);
			if (!PlayerNameValidator.validate(player).valid()) return null;
			return new Line(player, header.group(3), outgoing, time);
		}
		var direct = DIRECT.matcher(text);
		return direct.matches() && !self(direct.group(1), own)
				? new Line(direct.group(1), direct.group(2), false, time) : null;
	}

	private static boolean self(String name, String own) {
		return name.equalsIgnoreCase(own) || switch (name.toLowerCase(Locale.ROOT)) {
			case "я", "вы", "мне", "вам", "ты", "тебе" -> true;
			default -> false;
		};
	}

	void connect(Path root, String address) {
		disconnect();
		var archive = new PrivateDialogStore(root, address);
		try {
			conversations.putAll(archive.load());
			existing.addAll(conversations.keySet());
			store = archive;
		} catch (IOException | RuntimeException error) {
			failed = true;
			CndlChatPlusClient.LOGGER.error("Не удалось загрузить мессенджер. Запись отключена");
		}
	}

	void record(String text, String own, long time, boolean restored) {
		Line line = parse(text, own, time);
		if (line == null) return;
		String key = line.player().toLowerCase(Locale.ROOT);
		// An empty saved conversation also suppresses imports from ordinary chat.
		if (restored && existing.contains(key)) return;
		conversations.computeIfAbsent(key, ignored -> new ArrayList<>()).add(line);
		dirty.add(key);
		if (!line.outgoing() && !restored) unread.merge(key, 1, Integer::sum);
		revision++;
	}

	void tick() {
		if (saving != null && !saving.isDone()) return;
		finishSave();
		if (retryTicks > 0) {
			retryTicks--;
			return;
		}
		if (store == null || dirty.isEmpty()) return;
		var archive = store;
		Map<String, List<Line>> batch = new HashMap<>();
		for (String key : dirty) batch.put(key, List.copyOf(conversations.get(key)));
		dirty.clear();
		saving = CompletableFuture.supplyAsync(() -> {
			Set<String> failures = new HashSet<>();
			batch.forEach((key, lines) -> {
				if (!save(archive, key, lines)) failures.add(key);
			});
			return failures;
		});
	}

	private static boolean save(PrivateDialogStore archive, String key, List<Line> lines) {
		try {
			archive.save(key, lines);
			return true;
		} catch (IOException | RuntimeException error) {
			CndlChatPlusClient.LOGGER.error("Не удалось сохранить беседу в мессенджере");
			return false;
		}
	}

	private void finishSave() {
		if (saving == null) return;
		Set<String> failures = saving.join();
		saving = null;
		failed = !failures.isEmpty();
		dirty.addAll(failures);
		retryTicks = failed ? 200 : 0;
	}

	boolean failed() {
		return failed;
	}

	boolean clearConversation(String player) {
		String key = player.toLowerCase(Locale.ROOT);
		finishSave();
		if (store == null || !save(store, key, List.of())) return false;
		dirty.remove(key);
		existing.add(key);
		conversations.remove(key);
		unread.remove(key);
		revision++;
		return true;
	}

	int revision() {
		return revision;
	}

	void disconnect() {
		finishSave();
		if (store != null) {
			for (String key : dirty) save(store, key, conversations.get(key));
		}
		store = null;
		failed = false;
		retryTicks = 0;
		dirty.clear();
		existing.clear();
		conversations.clear();
		unread.clear();
		revision++;
	}

	int unread(String player) {
		return unread.getOrDefault(player.toLowerCase(Locale.ROOT), 0);
	}

	void read(String player) {
		unread.remove(player.toLowerCase(Locale.ROOT));
	}

	List<Line> history(String player) {
		return java.util.Collections.unmodifiableList(conversations.getOrDefault(player.toLowerCase(Locale.ROOT), List.of()));
	}

	static String key(String address, String player) {
		return address + "/" + player.toLowerCase(Locale.ROOT);
	}

	List<String> players(String address, Set<String> pinned, String query) {
		Map<String, String> players = new java.util.LinkedHashMap<>();
		conversations.values().stream().filter(lines -> !lines.isEmpty()).map(List::getLast)
				.sorted(Comparator.comparingLong(Line::time).reversed())
				.forEach(line -> players.put(line.player().toLowerCase(Locale.ROOT), line.player()));
		String prefix = address + "/";
		pinned.forEach(key -> {
			if (!key.startsWith(prefix)) return;
			String name = key.substring(prefix.length());
			if (PlayerNameValidator.validate(name).valid()) players.putIfAbsent(name, name);
		});
		String needle = query.strip().toLowerCase(Locale.ROOT);
		return players.entrySet().stream().filter(entry -> entry.getKey().contains(needle))
				.sorted(Comparator.comparing(entry -> !pinned.contains(prefix + entry.getKey())))
				.map(Map.Entry::getValue).toList();
	}
}
