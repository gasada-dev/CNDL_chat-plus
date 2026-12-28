package ru.gasada.cndlchatplus;

import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;

public final class ChatBookmarkStore {
	static final String NOTE = "NOTE";
	public static final int MAX_TEXT_LENGTH = 8_192;
	public static final int MAX_SENDER_LENGTH = 64;
	private static final int MAX_ID_LENGTH = 128;
	private static final long MAX_FILE_BYTES = 64L * 1024 * 1024;
	private static final Gson GSON = new Gson();
	private static final Type BOOKMARK_LIST_TYPE = new TypeToken<List<ChatBookmark>>() { }.getType();
	private final Path directory;
	private final LongSupplier clock;
	private final List<ChatBookmark> bookmarks = new ArrayList<>();
	private String serverKey;
	private String scopeLabel = "Текущая сессия";
	private boolean dirty;
	private boolean lastSaveSucceeded = true;
	private boolean preserveBeforeSave;
	private final Map<String, PendingSave> pendingSaves = new HashMap<>();

	private record PendingSave(List<ChatBookmark> bookmarks, boolean preserveBeforeSave) { }

	public ChatBookmarkStore(Path directory) {
		this(directory, System::currentTimeMillis);
	}

	ChatBookmarkStore(Path directory, LongSupplier clock) {
		this.directory = directory;
		this.clock = clock;
	}

	public void connect(String newServerKey, String newScopeLabel) {
		retainUnsavedScope();
		serverKey = newServerKey;
		scopeLabel = newScopeLabel == null || newScopeLabel.isBlank() ? "Текущая сессия" : newScopeLabel;
		bookmarks.clear();
		dirty = false;
		preserveBeforeSave = false;
		lastSaveSucceeded = true;
		if (serverKey != null) {
			PendingSave pending = pendingSaves.get(serverKey);
			if (pending == null) {
				bookmarks.addAll(load(serverKey));
			} else {
				bookmarks.addAll(pending.bookmarks());
				preserveBeforeSave = pending.preserveBeforeSave();
				dirty = true;
				lastSaveSucceeded = save();
			}
		}
		purgeExpired();
	}

	public void disconnect() {
		retainUnsavedScope();
		serverKey = null;
		scopeLabel = "Текущая сессия";
		bookmarks.clear();
		dirty = false;
		preserveBeforeSave = false;
	}

	private void retainUnsavedScope() {
		if (serverKey != null && dirty) {
			lastSaveSucceeded = save();
			if (!lastSaveSucceeded) {
				pendingSaves.put(serverKey, new PendingSave(List.copyOf(bookmarks), preserveBeforeSave));
			}
		}
	}

	public ChatBookmark add(ChatTab channel, String sender, String text) {
		return insert(sanitizeChannel(channel == null ? null : channel.name()), sanitizeSender(sender), text);
	}

	ChatBookmark addNote(String text) {
		if (serverKey == null) return null;
		return insert(NOTE, null, text);
	}

	private ChatBookmark insert(String channel, String sender, String text) {
		String canonical = sanitizeText(text, channel);
		if (canonical.isBlank()) return null;
		ChatBookmark bookmark = new ChatBookmark(UUID.randomUUID().toString(), clock.getAsLong(), null,
				channel, sender, canonical);
		bookmarks.addFirst(bookmark);
		saveAfterMutation();
		return bookmark;
	}

	public boolean remove(String id) {
		return changeDeletion(id, true);
	}

	boolean restore(String id) {
		purgeExpired();
		return changeDeletion(id, false);
	}

	private boolean changeDeletion(String id, boolean delete) {
		for (int i = 0; i < bookmarks.size(); i++) {
			var entry = bookmarks.get(i);
			if (entry.id().equals(id) && (entry.deletedAt() == 0) == delete) {
				bookmarks.set(i, entry.withDeletion(delete ? Math.max(1, clock.getAsLong()) : 0));
				saveAfterMutation();
				return true;
			}
		}
		return false;
	}

	void purgeExpired() {
		long now = clock.getAsLong();
		if (bookmarks.removeIf(entry -> TrashRetention.expired(entry.deletedAt(), now))) saveAfterMutation();
	}

	List<ChatBookmark> trash() {
		return bookmarks.stream().filter(entry -> entry.deletedAt() > 0)
				.sorted(Comparator.comparingLong(ChatBookmark::deletedAt).reversed()).toList();
	}

	public boolean updateText(String id, String text) {
		if (id == null) return false;
		for (int index = 0; index < bookmarks.size(); index++) {
			ChatBookmark bookmark = bookmarks.get(index);
			if (bookmark.deletedAt() != 0 || !id.equals(bookmark.id())) continue;
			String canonical = sanitizeText(text, bookmark.channel());
			if (canonical.isBlank()) return false;
			bookmarks.set(index, new ChatBookmark(bookmark.id(), bookmark.savedAtMillis(),
					bookmark.messageTimestampMillis(), bookmark.channel(), bookmark.sender(), canonical));
			saveAfterMutation();
			return true;
		}
		return false;
	}

	public void clear() {
		if (snapshot().isEmpty()) return;
		long now = Math.max(1, clock.getAsLong());
		bookmarks.replaceAll(entry -> entry.deletedAt() == 0 ? entry.withDeletion(now) : entry);
		saveAfterMutation();
	}

	public List<ChatBookmark> snapshot() {
		return bookmarks.stream().filter(entry -> entry.deletedAt() == 0).toList();
	}

	public String scopeLabel() {
		return scopeLabel;
	}

	public boolean lastSaveSucceeded() {
		return lastSaveSucceeded;
	}

	private void saveAfterMutation() {
		dirty = true;
		lastSaveSucceeded = serverKey == null || save();
		if (!lastSaveSucceeded) {
			CndlChatPlusClient.LOGGER.warn("Заметки текущего сервера не сохранены");
		}
	}

	private List<ChatBookmark> load(String key) {
		Path path = pathFor(key);
		preserveBeforeSave = false;
		if (!Files.exists(path)) return List.of();
		try {
			if (Files.size(path) > MAX_FILE_BYTES) throw new IOException("bookmark file is too large");
			List<ChatBookmark> valid = new ArrayList<>();
			Set<String> ids = new HashSet<>();
			boolean malformedEntryLogged = false;
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				JsonReader json = new JsonReader(reader);
				json.beginArray();
				while (json.hasNext()) {
					JsonElement element = JsonParser.parseReader(json);
					if (!element.isJsonObject()) {
						preserveBeforeSave = true;
						continue;
					}
					try {
						ChatBookmark sanitized = sanitize(GSON.fromJson(element, ChatBookmark.class));
						if (sanitized != null && ids.add(sanitized.id())) {
							valid.add(sanitized);
						} else {
							preserveBeforeSave = true;
						}
					} catch (RuntimeException error) {
						preserveBeforeSave = true;
						if (!malformedEntryLogged) {
							CndlChatPlusClient.LOGGER.warn("Повреждённая запись заметок {} пропущена",
									path.getFileName());
							malformedEntryLogged = true;
						}
					}
				}
			}
			valid.sort(Comparator.comparingLong(ChatBookmark::savedAtMillis).reversed());
			return valid;
		} catch (Exception exception) {
			preserveBeforeSave = true;
			CndlChatPlusClient.LOGGER.warn("Не удалось прочитать заметки {}: {}",
					path.getFileName(), exception.toString());
			return List.of();
		}
	}

	private boolean save() {
		Path path = pathFor(serverKey);
		Path temporaryPath = path.resolveSibling(path.getFileName() + ".tmp");
		try {
			Files.createDirectories(directory);
			if (preserveBeforeSave && Files.exists(path)) preserveUnreadableFile(path);
			byte[] serialized = GSON.toJson(bookmarks, BOOKMARK_LIST_TYPE).getBytes(StandardCharsets.UTF_8);
			if (serialized.length > MAX_FILE_BYTES) throw new IOException("bookmark file is too large");
			Files.write(temporaryPath, serialized);
			try {
				Files.move(temporaryPath, path, StandardCopyOption.REPLACE_EXISTING,
						StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException unsupported) {
				Files.move(temporaryPath, path, StandardCopyOption.REPLACE_EXISTING);
			}
			dirty = false;
			preserveBeforeSave = false;
			pendingSaves.remove(serverKey);
			return true;
		} catch (IOException exception) {
			try {
				Files.deleteIfExists(temporaryPath);
			} catch (IOException cleanupError) {
				exception.addSuppressed(cleanupError);
			}
			CndlChatPlusClient.LOGGER.error("Не удалось сохранить заметки {}", path.getFileName(), exception);
			return false;
		}
	}

	private static void preserveUnreadableFile(Path path) throws IOException {
		Path backup = path.resolveSibling(path.getFileName() + ".unreadable-" + UUID.randomUUID() + ".bak");
		try {
			Files.move(path, backup, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException unsupported) {
			Files.move(path, backup);
		}
	}

	private ChatBookmark sanitize(ChatBookmark bookmark) {
		if (bookmark == null || bookmark.id() == null || bookmark.id().isBlank()
				|| bookmark.id().trim().length() > MAX_ID_LENGTH
				|| bookmark.savedAtMillis() <= 0 || bookmark.text() == null || bookmark.text().isBlank()) {
			return null;
		}
		String text = sanitizeText(bookmark.text(), bookmark.channel());
		if (text.isBlank()) return null;
		Long messageTimestamp = bookmark.messageTimestampMillis() != null
				&& bookmark.messageTimestampMillis() > 0 ? bookmark.messageTimestampMillis() : null;
		return new ChatBookmark(bookmark.id().trim(), bookmark.savedAtMillis(), messageTimestamp,
				sanitizeChannel(bookmark.channel()), sanitizeSender(bookmark.sender()), text, Math.max(0, bookmark.deletedAt()));
	}

	private static String sanitizeChannel(String channel) {
		if (NOTE.equals(channel)) return NOTE;
		try {
			ChatTab tab = ChatTab.valueOf(channel == null ? "" : channel);
			return tab == ChatTab.ALL ? ChatTab.SYSTEM.name() : tab.name();
		} catch (IllegalArgumentException exception) {
			return ChatTab.SYSTEM.name();
		}
	}

	private static String sanitizeSender(String sender) {
		if (sender == null || sender.isBlank()) return null;
		String trimmed = sender.trim();
		return trimmed.length() <= MAX_SENDER_LENGTH ? trimmed : trimmed.substring(0, MAX_SENDER_LENGTH);
	}

	private static String sanitizeText(String text, String channel) {
		if (text == null) return "";
		String value = (NOTE.equals(channel) ? text : ChatMessageTextSanitizer.stripSyntheticLabels(text)).trim();
		return value.length() <= MAX_TEXT_LENGTH ? value : value.substring(0, MAX_TEXT_LENGTH);
	}

	private Path pathFor(String key) {
		return directory.resolve(key + ".json");
	}
}
