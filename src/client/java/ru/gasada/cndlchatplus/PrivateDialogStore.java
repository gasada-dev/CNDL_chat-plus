package ru.gasada.cndlchatplus;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

import com.google.gson.Gson;

final class PrivateDialogStore {
	private static final Gson GSON = new Gson();
	private final Path directory;
	private final Set<String> damaged = new HashSet<>();

	PrivateDialogStore(Path root, String address) {
		directory = root.resolve(UUID.nameUUIDFromBytes(address.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
	}

	Map<String, List<PrivateDialogs.Line>> load() throws IOException {
		Map<String, List<PrivateDialogs.Line>> conversations = new HashMap<>();
		if (Files.notExists(directory)) return conversations;
		try (var files = Files.newDirectoryStream(directory, "pm-*.jsonl")) {
			for (Path file : files) {
				String name = file.getFileName().toString();
				String player = name.substring(3, name.length() - 6).toLowerCase(Locale.ROOT);
				if (!PlayerNameValidator.validate(player).valid()) continue;
				List<PrivateDialogs.Line> lines = new ArrayList<>();
				try (var reader = Files.newBufferedReader(file)) {
					String row;
					while ((row = reader.readLine()) != null) {
						try {
							var line = GSON.fromJson(row, PrivateDialogs.Line.class);
							if (line == null || !player.equalsIgnoreCase(line.player()) || line.text() == null) {
								damaged.add(player);
							} else {
								lines.add(line);
							}
						} catch (com.google.gson.JsonParseException malformed) {
							damaged.add(player);
						}
					}
				} catch (IOException unreadable) {
					damaged.add(player);
				}
				if (damaged.contains(player)) {
					CndlChatPlusClient.LOGGER.warn("Не удалось полностью прочитать беседу в мессенджере");
				}
				conversations.put(player, lines);
			}
		}
		return conversations;
	}

	void save(String player, List<PrivateDialogs.Line> lines) throws IOException {
		if (!PlayerNameValidator.validate(player).valid()) throw new IOException("Invalid player");
		Files.createDirectories(directory);
		Path target = directory.resolve("pm-" + player + ".jsonl");
		if (damaged.contains(player)) {
			if (!Files.isRegularFile(target)) throw new IOException("Cannot back up conversation");
			Files.copy(target, target.resolveSibling(target.getFileName() + "." + UUID.randomUUID() + ".bak"));
			damaged.remove(player);
		}
		Path temp = Files.createTempFile(directory, "pm-", ".tmp");
		try {
			try (var writer = Files.newBufferedWriter(temp)) {
				for (var line : lines) {
					writer.write(GSON.toJson(line));
					writer.newLine();
				}
			}
			try {
				Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException unsupported) {
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}
}
