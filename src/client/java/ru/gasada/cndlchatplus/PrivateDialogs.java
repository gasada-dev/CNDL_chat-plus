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
	private final Map<String, List<Line>> trash = new HashMap<>();
	private final Set<String> archived = new HashSet<>();
	private final java.util.function.LongSupplier clock;
	private final Set<String> dirty = new HashSet<>();
	private final Set<String> existing = new HashSet<>();
	private PrivateDialogStore store;
	private CompletableFuture<Set<String>> saving;
	private int retryTicks;
	private boolean failed;
	private final Map<String, Integer> unread = new HashMap<>();
	private int revision;
	private int totalUnread;

	PrivateDialogs() {
		this(System::currentTimeMillis);
	}

	PrivateDialogs(java.util.function.LongSupplier clock) {
		this.clock = clock;
	}

	record Line(String player, String text, boolean outgoing, long time, boolean favorite, boolean archived, long deletedAt) {
		Line(String player, String text, boolean outgoing, long time) {
			this(player, text, outgoing, time, false, false, 0);
		}

		String quote(String ownName) {
			return (outgoing ? ownName : player) + ": \"" + text.replace('\n', ' ') + "\"";
		}

		Line flags(boolean star, boolean archive, long deletion) {
			return new Line(player, text, outgoing, time, star, archive, deletion);
		}
	}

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
			archive.load().forEach((key, lines) -> {
				existing.add(key);
				for (Line line : lines) {
					if (line.deletedAt() > 0) {
						trash.computeIfAbsent(key, ignored -> new ArrayList<>()).add(line);
					} else {
						if (line.archived()) archived.add(key);
						conversations.computeIfAbsent(key, ignored -> new ArrayList<>())
								.add(line.flags(line.favorite(), false, 0));
					}
				}
			});
			store = archive;
			purgeExpired();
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
		if (!restored) archived.remove(key);
		conversations.computeIfAbsent(key, ignored -> new ArrayList<>()).add(line);
		dirty.add(key);
		if (!line.outgoing() && !restored) {
			unread.merge(key, 1, Integer::sum);
			totalUnread++;
		}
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
		for (String key : dirty) batch.put(key, snapshot(key));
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

	// One atomic JSONL replacement covers both live and recoverable messages.
	private List<Line> snapshot(String key) {
		return snapshot(key, history(key), trash.getOrDefault(key, List.of()));
	}

	private List<Line> snapshot(String key, List<Line> live, List<Line> removed) {
		var lines = new ArrayList<>(live);
		if (archived.contains(key) && !lines.isEmpty()) {
			Line first = lines.getFirst();
			lines.set(0, first.flags(first.favorite(), true, 0));
		}
		lines.addAll(removed);
		return lines;
	}

	boolean archived(String player) {
		return archived.contains(player.toLowerCase(Locale.ROOT));
	}

	void toggleArchive(String player) {
		String key = player.toLowerCase(Locale.ROOT);
		if (history(key).isEmpty()) return;
		if (!archived.remove(key)) archived.add(key);
		dirty.add(key);
		revision++;
	}

	void favorite(String player, Set<Integer> indices, boolean value) {
		String key = player.toLowerCase(Locale.ROOT);
		List<Line> lines = conversations.get(key);
		if (lines == null) return;
		for (int index : indices) {
			Line line = lines.get(index);
			lines.set(index, line.flags(value, false, 0));
		}
		dirty.add(key);
		revision++;
	}

	int firstUnread(String player) {
		int count = unread(player);
		if (count == 0) return -1;
		List<Line> lines = history(player);
		for (int i = lines.size() - 1; i >= 0; i--) {
			if (!lines.get(i).outgoing() && --count == 0) return i;
		}
		return -1;
	}

	boolean clearConversation(String player) {
		return delete(player, null);
	}

	boolean delete(String player, Set<Integer> indices) {
		String key = player.toLowerCase(Locale.ROOT);
		List<Line> lines = history(key);
		if (lines.isEmpty()) return false;
		List<Line> kept = new ArrayList<>();
		List<Line> removed = new ArrayList<>(trash.getOrDefault(key, List.of()));
		long now = Math.max(1, clock.getAsLong());
		int first = firstUnread(key);
		int remaining = 0;
		for (int i = 0; i < lines.size(); i++) {
			Line line = lines.get(i);
			if (indices == null || indices.contains(i)) {
				removed.add(line.flags(line.favorite(), false, now));
			} else {
				kept.add(line);
				if (first >= 0 && i >= first && !line.outgoing()) remaining++;
			}
		}
		finishSave();
		if (store == null || !save(store, key, snapshot(key, kept, removed))) return false;
		dirty.remove(key);
		existing.add(key);
		conversations.put(key, kept);
		if (kept.isEmpty()) archived.remove(key);
		trash.put(key, removed);
		read(key);
		if (remaining > 0) unread.put(key, remaining);
		totalUnread += remaining;
		revision++;
		return true;
	}

	List<String> deletedPlayers() {
		return trash.values().stream().map(List::getLast)
				.sorted(Comparator.comparingLong(Line::deletedAt).reversed()).map(Line::player).toList();
	}

	boolean restore(String player) {
		purgeExpired();
		String key = player.toLowerCase(Locale.ROOT);
		List<Line> removed = trash.get(key);
		if (removed == null) return false;
		List<Line> merged = new ArrayList<>();
		for (Line line : removed) merged.add(line.flags(line.favorite(), false, 0));
		merged.addAll(history(key));
		merged.sort(Comparator.comparingLong(Line::time));
		finishSave();
		if (store == null || !save(store, key, merged)) return false;
		dirty.remove(key);
		trash.remove(key);
		archived.remove(key);
		conversations.put(key, merged);
		revision++;
		return true;
	}

	void purgeExpired() {
		long now = clock.getAsLong();
		trash.forEach((key, lines) -> {
			if (lines.removeIf(line -> TrashRetention.expired(line.deletedAt(), now))) {
				dirty.add(key);
				revision++;
			}
		});
		trash.values().removeIf(List::isEmpty);
	}

	int revision() {
		return revision;
	}

	void disconnect() {
		finishSave();
		if (store != null) {
			for (String key : dirty) save(store, key, snapshot(key));
		}
		store = null;
		failed = false;
		retryTicks = 0;
		dirty.clear();
		existing.clear();
		conversations.clear();
		trash.clear();
		archived.clear();
		unread.clear();
		totalUnread = 0;
		revision++;
	}

	int unread(String player) {
		return unread.getOrDefault(player.toLowerCase(Locale.ROOT), 0);
	}

	int totalUnread() {
		return totalUnread;
	}

	void read(String player) {
		Integer count = unread.remove(player.toLowerCase(Locale.ROOT));
		if (count != null) totalUnread -= count;
	}

	List<Line> history(String player) {
		return java.util.Collections.unmodifiableList(conversations.getOrDefault(player.toLowerCase(Locale.ROOT), List.of()));
	}

	static String key(String address, String player) {
		return address + "/" + player.toLowerCase(Locale.ROOT);
	}

	List<String> players(String address, Set<String> pinned, String query) {
		return players(address, pinned, query, false);
	}

	List<String> players(String address, Set<String> pinned, String query, boolean inArchive) {
		return players(address, pinned, query, inArchive, List.of());
	}

	List<String> players(String address, Set<String> pinned, String query, boolean inArchive, List<String> suggestions) {
		Map<String, String> players = new java.util.LinkedHashMap<>();
		conversations.values().stream().filter(lines -> !lines.isEmpty()).map(List::getLast)
				.sorted(Comparator.comparingLong(Line::time).reversed())
				.forEach(line -> players.put(line.player().toLowerCase(Locale.ROOT), line.player()));
		String prefix = address + "/";
		pinned.forEach(key -> {
			if (!key.startsWith(prefix)) return;
			String name = key.substring(prefix.length());
			if (PlayerNameValidator.validate(name).valid() && !existing.contains(name)) players.putIfAbsent(name, name);
		});
		String needle = query.strip().toLowerCase(Locale.ROOT);
		if (!inArchive && !needle.isEmpty()) {
			for (String name : suggestions) {
				if (PlayerNameValidator.validate(name).valid()) players.putIfAbsent(name.toLowerCase(Locale.ROOT), name);
			}
		}
		return players.entrySet().stream().filter(entry -> archived.contains(entry.getKey()) == inArchive)
				.filter(entry -> entry.getKey().contains(needle))
				.sorted(Comparator.comparing(entry -> !pinned.contains(prefix + entry.getKey())))
				.map(Map.Entry::getValue).toList();
	}
}
