package ru.gasada.cndlchatplus;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

public final class UpdateChecker {
	private static final String PROJECT_ID = "Ds5y4aj2";
	static final String VERSIONS_URL = "https://modrinth.com/mod/cndl_chat-plus/versions";
	static final int MAX_BODY_BYTES = 1_048_576;
	static final int MAX_RELEASE_NOTES_BYTES = 4_096;
	private static final Gson GSON = new Gson();
	private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(4))
			.followRedirects(HttpClient.Redirect.NEVER)
			.build();

	private final String gameVersion = installedVersion("minecraft");
	private final AtomicReference<CheckState> state = new AtomicReference<>(CheckState.NOT_STARTED);
	private final AtomicReference<UpdateInfo> availableUpdate = new AtomicReference<>();
	private final String currentVersion = installedVersion(CndlChatPlusClient.MOD_ID);

	private static String installedVersion(String id) {
		return FabricLoader.getInstance().getModContainer(id)
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("0.0.0");
	}

	static URI releaseUri(String game) {
		return URI.create("https://api.modrinth.com/v2/project/" + PROJECT_ID
				+ "/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%22" + game + "%22%5D");
	}

	private void start() {
		if (!state.compareAndSet(CheckState.NOT_STARTED, CheckState.CHECKING)) return;
		if (!UpdateVersion.isStrictManifestVersion(gameVersion)) {
			state.set(CheckState.FAILED);
			return;
		}
		HttpRequest request = HttpRequest.newBuilder(releaseUri(gameVersion))
				.timeout(Duration.ofSeconds(10))
				.header("User-Agent", "gasada-dev/CNDL_chat-plus/" + currentVersion)
				.header("Cache-Control", "no-cache")
				.header("Accept", "application/json")
				.GET().build();

		HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream())
				.thenAccept(this::handleResponse)
				.exceptionally(exception -> {
					state.set(CheckState.FAILED);
					CndlChatPlusClient.LOGGER.debug("Проверка обновления недоступна", exception);
					return null;
				});
	}

	private void handleResponse(HttpResponse<InputStream> response) {
		if (response.statusCode() != 200) {
			closeQuietly(response.body());
			state.set(CheckState.FAILED);
			return;
		}
		String contentType = response.headers().firstValue("Content-Type").orElse("");
		if (!isAllowedContentType(contentType)) {
			closeQuietly(response.body());
			state.set(CheckState.FAILED);
			return;
		}
		try (InputStream body = response.body()) {
			byte[] bytes = body.readNBytes(MAX_BODY_BYTES + 1);
			if (bytes.length > MAX_BODY_BYTES) {
				state.set(CheckState.FAILED);
				return;
			}
			UpdateInfo info = parseRelease(bytes, gameVersion);
			if (info != null
					&& UpdateVersion.compare(info.version(), currentVersion) > 0) {
				availableUpdate.set(info);
				state.set(CheckState.AVAILABLE);
			} else {
				state.set(CheckState.NO_UPDATE);
			}
		} catch (IOException | RuntimeException exception) {
			state.set(CheckState.FAILED);
			CndlChatPlusClient.LOGGER.debug("Некорректный ответ Modrinth", exception);
		}
	}

	public void tick(Minecraft minecraft) {
		Screen currentScreen = ClientUi.currentScreen(minecraft);
		if (state.get() == CheckState.NOT_STARTED) {
			if (minecraft.getConnection() == null || currentScreen != null) return;
			start();
		}
		UpdateInfo info = availableUpdate.get();
		if (state.get() != CheckState.AVAILABLE || info == null
				|| minecraft.getConnection() == null || currentScreen != null) return;
		state.set(CheckState.SHOWN);
		ClientUi.setScreen(minecraft, new UpdateAvailableScreen(currentScreen, currentVersion, info));
	}

	static UpdateInfo parseRelease(byte[] bytes, String game) {
		if (bytes == null || bytes.length > MAX_BODY_BYTES) return null;
		try {
			String json = StandardCharsets.UTF_8.newDecoder()
					.onMalformedInput(CodingErrorAction.REPORT)
					.onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(bytes)).toString();
			ReleaseDto[] releases = GSON.fromJson(json, ReleaseDto[].class);
			if (releases == null) return null;
			UpdateInfo latest = null;
			for (ReleaseDto release : releases) {
				if (release == null || !PROJECT_ID.equals(release.project_id)
						|| !"release".equals(release.version_type) || !"listed".equals(release.status)
						|| release.loaders == null || !release.loaders.contains("fabric")
						|| release.game_versions == null || !release.game_versions.contains(game)
						|| release.files == null || !UpdateVersion.isStrictManifestVersion(release.version_number)) continue;
				String version = release.version_number;
				String expected = "CNDL_chat+-" + version + "-mc" + game + ".jar";
				if (release.files.stream().noneMatch(file -> file != null && file.primary
						&& expected.equals(file.filename))) continue;
				if (release.changelog != null
						&& release.changelog.getBytes(StandardCharsets.UTF_8).length > MAX_RELEASE_NOTES_BYTES) continue;
				if (latest == null || UpdateVersion.compare(version, latest.version()) > 0) {
					latest = new UpdateInfo(version, release.changelog);
				}
			}
			return latest;
		} catch (CharacterCodingException | RuntimeException exception) {
			return null;
		}
	}

	static URI versionsFor(String minecraftVersion) {
		return URI.create(VERSIONS_URL + "?g=" + minecraftVersion);
	}

	static boolean isAllowedContentType(String contentType) {
		String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
		return normalized.startsWith("application/json") || normalized.startsWith("text/plain");
	}

	CheckState state() { return state.get(); }

	private static void closeQuietly(InputStream stream) {
		try {
			stream.close();
		} catch (IOException exception) {
			CndlChatPlusClient.LOGGER.debug("Не удалось закрыть update response body", exception);
		}
	}

	public enum CheckState { NOT_STARTED, CHECKING, NO_UPDATE, AVAILABLE, FAILED, SHOWN }
	public record UpdateInfo(String version, String message) { }
	private record ReleaseDto(String project_id, String version_number, String version_type, String status,
			List<String> loaders, List<String> game_versions, List<FileDto> files, String changelog) { }
	private record FileDto(String filename, boolean primary) { }
}
